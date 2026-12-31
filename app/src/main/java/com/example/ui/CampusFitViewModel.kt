package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.data.CampusFitRepository
import com.example.data.DateUtils
import com.example.model.ActivityEntry
import com.example.model.ActivityType
import com.example.model.CampusFitUiState
import com.example.model.DEFAULT_DAILY_GOAL_MINUTES
import com.example.model.DaySummary
import com.example.model.MAX_MINUTES
import com.example.model.MIN_MINUTES
import com.example.model.WATER_STEP_ML
import com.example.model.WaterEntry
import java.util.TimeZone
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface MinutesValidationResult {
    data class Valid(val minutes: Int) : MinutesValidationResult
    data object Empty : MinutesValidationResult
    data object NotWholeNumber : MinutesValidationResult
    data object OutOfRange : MinutesValidationResult
}

object MinutesValidator {
    fun validate(rawInput: String): MinutesValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return MinutesValidationResult.Empty
        if (trimmed.contains('.') || trimmed.contains(',')) {
            return MinutesValidationResult.NotWholeNumber
        }
        val parsed = trimmed.toIntOrNull() ?: return MinutesValidationResult.NotWholeNumber
        if (parsed !in MIN_MINUTES..MAX_MINUTES) {
            return MinutesValidationResult.OutOfRange
        }
        return MinutesValidationResult.Valid(parsed)
    }
}

/**
 * Single ViewModel holding all CampusFit state in memory and persisting changes via
 * [CampusFitRepository]. All displayed totals are derived directly from the entry lists.
 */
class CampusFitViewModel(
    private val repository: CampusFitRepository,
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
    private val timeZoneProvider: () -> TimeZone = { TimeZone.getDefault() },
) : ViewModel() {

    private var dailyGoalMinutes: Int = DEFAULT_DAILY_GOAL_MINUTES
    private var activityEntries: List<ActivityEntry> = emptyList()
    private var waterEntries: List<WaterEntry> = emptyList()
    private var lastDeletedActivity: ActivityEntry? = null
    private var selectedWeekDateKey: String = ""

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<CampusFitUiState> = _uiState.asStateFlow()

    init {
        val stored = repository.load()
        dailyGoalMinutes = stored.dailyGoalMinutes
        activityEntries = stored.activityEntries
        waterEntries = stored.waterEntries
        selectedWeekDateKey = currentDateKey()
        emitState()
    }

    fun refreshDate() {
        val newToday = currentDateKey()
        val currentState = _uiState.value
        val validWeekKeys = DateUtils.lastSevenDateKeys(nowMillisProvider(), timeZoneProvider())
        if (newToday != currentState.todayDateKey || selectedWeekDateKey !in validWeekKeys) {
            // If the user was looking at "yesterday" as today, move selection to the new today.
            if (selectedWeekDateKey == currentState.todayDateKey || selectedWeekDateKey !in validWeekKeys) {
                selectedWeekDateKey = newToday
            }
            emitState()
        }
    }

    fun millisUntilNextLocalMidnight(): Long {
        return DateUtils.millisUntilNextLocalMidnight(nowMillisProvider(), timeZoneProvider())
    }

    fun logActivity(type: ActivityType, minutes: Int): Boolean {
        if (minutes !in MIN_MINUTES..MAX_MINUTES) return false
        val now = nowMillisProvider()
        val dateKey = DateUtils.dateKeyForMillis(now, timeZoneProvider())
        val entry = ActivityEntry(
            id = UUID.randomUUID().toString(),
            dateKey = dateKey,
            type = type,
            minutes = minutes,
            createdAtMillis = now,
        )
        activityEntries = activityEntries + entry
        selectedWeekDateKey = dateKey
        repository.saveActivities(activityEntries)
        emitState()
        return true
    }

    /**
     * Deletes an activity entry and remembers it so the user can immediately undo.
     * Returns the deleted entry if found, or null otherwise.
     */
    fun deleteActivity(entryId: String): ActivityEntry? {
        val target = activityEntries.firstOrNull { it.id == entryId } ?: return null
        lastDeletedActivity = target
        activityEntries = activityEntries.filterNot { it.id == entryId }
        repository.saveActivities(activityEntries)
        emitState()
        return target
    }

    /**
     * Restores the most recently deleted activity entry (or the specified one).
     */
    fun undoDeleteActivity(entry: ActivityEntry? = lastDeletedActivity): Boolean {
        val toRestore = entry ?: return false
        if (activityEntries.any { it.id == toRestore.id }) return false
        activityEntries = activityEntries + toRestore
        if (lastDeletedActivity?.id == toRestore.id) {
            lastDeletedActivity = null
        }
        repository.saveActivities(activityEntries)
        emitState()
        return true
    }

    fun addWater() {
        val now = nowMillisProvider()
        val dateKey = DateUtils.dateKeyForMillis(now, timeZoneProvider())
        val entry = WaterEntry(
            id = UUID.randomUUID().toString(),
            dateKey = dateKey,
            amountMl = WATER_STEP_ML,
            createdAtMillis = now,
        )
        waterEntries = waterEntries + entry
        repository.saveWater(waterEntries)
        emitState()
    }

    /**
     * Removes the most recent water entry logged for today.
     * Returns true if a drink was removed.
     */
    fun undoLastWaterToday(): Boolean {
        val today = currentDateKey()
        val lastToday = waterEntries
            .filter { it.dateKey == today }
            .maxByOrNull { it.createdAtMillis }
            ?: return false
        waterEntries = waterEntries.filterNot { it.id == lastToday.id }
        repository.saveWater(waterEntries)
        emitState()
        return true
    }

    fun updateDailyGoal(minutes: Int): Boolean {
        if (minutes !in MIN_MINUTES..MAX_MINUTES) return false
        dailyGoalMinutes = minutes
        repository.saveGoal(minutes)
        emitState()
        return true
    }

    fun selectWeekDay(dateKey: String) {
        if (_uiState.value.weekDays.any { it.dateKey == dateKey }) {
            selectedWeekDateKey = dateKey
            emitState()
        }
    }

    fun clearAll() {
        activityEntries = emptyList()
        waterEntries = emptyList()
        lastDeletedActivity = null
        dailyGoalMinutes = DEFAULT_DAILY_GOAL_MINUTES
        selectedWeekDateKey = currentDateKey()
        repository.clearAll()
        emitState()
    }

    private fun currentDateKey(): String {
        return DateUtils.dateKeyForMillis(nowMillisProvider(), timeZoneProvider())
    }

    private fun emitState() {
        _uiState.value = buildUiState()
    }

    private fun buildUiState(): CampusFitUiState {
        val now = nowMillisProvider()
        val tz = timeZoneProvider()
        val todayKey = DateUtils.dateKeyForMillis(now, tz)
        val weekKeys = DateUtils.lastSevenDateKeys(now, tz)

        val todayActivities = activityEntries
            .filter { it.dateKey == todayKey }
            .sortedByDescending { it.createdAtMillis }
        val todayWater = waterEntries.filter { it.dateKey == todayKey }

        val effectiveSelectedKey = if (selectedWeekDateKey in weekKeys) {
            selectedWeekDateKey
        } else {
            todayKey
        }

        val weekSummaries = weekKeys.map { dateKey ->
            val dayActivities = activityEntries
                .filter { it.dateKey == dateKey }
                .sortedByDescending { it.createdAtMillis }
            val dayWaterMl = waterEntries
                .filter { it.dateKey == dateKey }
                .sumOf { it.amountMl }
            DaySummary(
                dateKey = dateKey,
                shortDayLabel = DateUtils.formatShortDay(dateKey, timeZone = tz),
                dayNumberLabel = DateUtils.formatDayNumber(dateKey, timeZone = tz),
                fullDateLabel = DateUtils.formatFullDate(dateKey, timeZone = tz),
                isToday = dateKey == todayKey,
                activeMinutes = dayActivities.sumOf { it.minutes },
                waterMl = dayWaterMl,
                activities = dayActivities,
            )
        }

        return CampusFitUiState(
            todayDateKey = todayKey,
            todayFormattedDate = DateUtils.formatFullDate(todayKey, timeZone = tz),
            dailyGoalMinutes = dailyGoalMinutes,
            todayActiveMinutes = todayActivities.sumOf { it.minutes },
            todayWaterMl = todayWater.sumOf { it.amountMl },
            todayWaterCount = todayWater.size,
            todayEntries = todayActivities,
            weekDays = weekSummaries,
            weeklyActiveMinutes = weekSummaries.sumOf { it.activeMinutes },
            weeklyWaterMl = weekSummaries.sumOf { it.waterMl },
            selectedWeekDateKey = effectiveSelectedKey,
        )
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CampusFitViewModel(CampusFitRepository(context.applicationContext)) as T
        }
    }
}
