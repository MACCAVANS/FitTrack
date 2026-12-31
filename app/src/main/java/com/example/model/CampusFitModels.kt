package com.example.model

import androidx.annotation.StringRes
import com.example.R

const val DEFAULT_DAILY_GOAL_MINUTES = 30
const val MIN_MINUTES = 1
const val MAX_MINUTES = 1440
const val WATER_STEP_ML = 250

enum class AppTab(@StringRes val labelRes: Int) {
    TODAY(R.string.tab_today),
    WEEK(R.string.tab_week),
}

enum class ActivityType(
    val storageKey: String,
    @StringRes val labelRes: Int,
) {
    WALKING("WALKING", R.string.activity_walking),
    CYCLING("CYCLING", R.string.activity_cycling),
    BADMINTON("BADMINTON", R.string.activity_badminton),
    GYM("GYM", R.string.activity_gym),
    OTHER("OTHER", R.string.activity_other);

    companion object {
        fun fromStorageKey(key: String?): ActivityType? {
            return entries.firstOrNull { it.storageKey == key }
        }
    }
}

data class ActivityEntry(
    val id: String,
    val dateKey: String,
    val type: ActivityType,
    val minutes: Int,
    val createdAtMillis: Long,
)

data class WaterEntry(
    val id: String,
    val dateKey: String,
    val amountMl: Int,
    val createdAtMillis: Long,
)

data class DaySummary(
    val dateKey: String,
    val shortDayLabel: String,
    val dayNumberLabel: String,
    val fullDateLabel: String,
    val isToday: Boolean,
    val activeMinutes: Int,
    val waterMl: Int,
    val activities: List<ActivityEntry>,
)

data class CampusFitUiState(
    val todayDateKey: String,
    val todayFormattedDate: String,
    val dailyGoalMinutes: Int = DEFAULT_DAILY_GOAL_MINUTES,
    val todayActiveMinutes: Int = 0,
    val todayWaterMl: Int = 0,
    val todayWaterCount: Int = 0,
    val todayEntries: List<ActivityEntry> = emptyList(),
    val weekDays: List<DaySummary> = emptyList(),
    val weeklyActiveMinutes: Int = 0,
    val weeklyWaterMl: Int = 0,
    val selectedWeekDateKey: String = todayDateKey,
) {
    val goalProgressFraction: Float
        get() = if (dailyGoalMinutes <= 0) 0f else (todayActiveMinutes.toFloat() / dailyGoalMinutes).coerceIn(0f, 1f)

    val goalPercent: Int
        get() = if (dailyGoalMinutes <= 0) 0 else (todayActiveMinutes * 100) / dailyGoalMinutes

    val canUndoWaterToday: Boolean
        get() = todayWaterCount > 0

    val selectedDaySummary: DaySummary?
        get() = weekDays.firstOrNull { it.dateKey == selectedWeekDateKey } ?: weekDays.lastOrNull()

    val isWeekEmpty: Boolean
        get() = weeklyActiveMinutes == 0 && weeklyWaterMl == 0
}
