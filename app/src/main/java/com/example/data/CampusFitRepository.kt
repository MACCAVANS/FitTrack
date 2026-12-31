package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.ActivityEntry
import com.example.model.ActivityType
import com.example.model.DEFAULT_DAILY_GOAL_MINUTES
import com.example.model.MAX_MINUTES
import com.example.model.MIN_MINUTES
import com.example.model.WaterEntry
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class StoredCampusFitData(
    val dailyGoalMinutes: Int = DEFAULT_DAILY_GOAL_MINUTES,
    val activityEntries: List<ActivityEntry> = emptyList(),
    val waterEntries: List<WaterEntry> = emptyList(),
)

/**
 * Simple offline repository backed by SharedPreferences and org.json.
 * Totals are never stored — they are always derived from the entry lists.
 */
class CampusFitRepository(
    private val prefs: SharedPreferences,
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    fun load(): StoredCampusFitData {
        val rawGoal = prefs.getInt(KEY_DAILY_GOAL_MINUTES, DEFAULT_DAILY_GOAL_MINUTES)
        val validGoal = if (rawGoal in MIN_MINUTES..MAX_MINUTES) rawGoal else DEFAULT_DAILY_GOAL_MINUTES

        val activities = parseActivities(prefs.getString(KEY_ACTIVITIES_JSON, null))
        val water = parseWater(prefs.getString(KEY_WATER_JSON, null))

        return StoredCampusFitData(
            dailyGoalMinutes = validGoal,
            activityEntries = activities,
            waterEntries = water,
        )
    }

    fun saveGoal(minutes: Int) {
        require(minutes in MIN_MINUTES..MAX_MINUTES) {
            "Daily goal must be between $MIN_MINUTES and $MAX_MINUTES minutes."
        }
        prefs.edit()
            .putInt(KEY_DAILY_GOAL_MINUTES, minutes)
            .apply()
    }

    fun saveActivities(entries: List<ActivityEntry>) {
        val array = JSONArray()
        for (entry in entries) {
            val obj = JSONObject().apply {
                put(FIELD_ID, entry.id)
                put(FIELD_DATE_KEY, entry.dateKey)
                put(FIELD_TYPE, entry.type.storageKey)
                put(FIELD_MINUTES, entry.minutes)
                put(FIELD_CREATED_AT, entry.createdAtMillis)
            }
            array.put(obj)
        }
        prefs.edit()
            .putString(KEY_ACTIVITIES_JSON, array.toString())
            .apply()
    }

    fun saveWater(entries: List<WaterEntry>) {
        val array = JSONArray()
        for (entry in entries) {
            val obj = JSONObject().apply {
                put(FIELD_ID, entry.id)
                put(FIELD_DATE_KEY, entry.dateKey)
                put(FIELD_AMOUNT_ML, entry.amountMl)
                put(FIELD_CREATED_AT, entry.createdAtMillis)
            }
            array.put(obj)
        }
        prefs.edit()
            .putString(KEY_WATER_JSON, array.toString())
            .apply()
    }

    fun clearAll() {
        prefs.edit()
            .remove(KEY_ACTIVITIES_JSON)
            .remove(KEY_WATER_JSON)
            .putInt(KEY_DAILY_GOAL_MINUTES, DEFAULT_DAILY_GOAL_MINUTES)
            .apply()
    }

    private fun parseActivities(json: String?): List<ActivityEntry> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString(FIELD_ID).takeIf { it.isNotBlank() } ?: continue
                    val dateKey = obj.optString(FIELD_DATE_KEY).takeIf { DateUtils.isValidDateKey(it) } ?: continue
                    val type = ActivityType.fromStorageKey(obj.optString(FIELD_TYPE)) ?: continue
                    val minutes = obj.optInt(FIELD_MINUTES, -1)
                    if (minutes !in MIN_MINUTES..MAX_MINUTES) continue
                    val createdAt = obj.optLong(FIELD_CREATED_AT, 0L)
                    add(
                        ActivityEntry(
                            id = id,
                            dateKey = dateKey,
                            type = type,
                            minutes = minutes,
                            createdAtMillis = createdAt,
                        )
                    )
                }
            }
        } catch (_: JSONException) {
            emptyList()
        }
    }

    private fun parseWater(json: String?): List<WaterEntry> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString(FIELD_ID).takeIf { it.isNotBlank() } ?: continue
                    val dateKey = obj.optString(FIELD_DATE_KEY).takeIf { DateUtils.isValidDateKey(it) } ?: continue
                    val amountMl = obj.optInt(FIELD_AMOUNT_ML, -1)
                    if (amountMl <= 0) continue
                    val createdAt = obj.optLong(FIELD_CREATED_AT, 0L)
                    add(
                        WaterEntry(
                            id = id,
                            dateKey = dateKey,
                            amountMl = amountMl,
                            createdAtMillis = createdAt,
                        )
                    )
                }
            }
        } catch (_: JSONException) {
            emptyList()
        }
    }

    companion object {
        const val PREFS_NAME = "campus_fit_prefs"
        private const val KEY_DAILY_GOAL_MINUTES = "daily_goal_minutes"
        private const val KEY_ACTIVITIES_JSON = "activity_entries_json"
        private const val KEY_WATER_JSON = "water_entries_json"

        private const val FIELD_ID = "id"
        private const val FIELD_DATE_KEY = "dateKey"
        private const val FIELD_TYPE = "type"
        private const val FIELD_MINUTES = "minutes"
        private const val FIELD_AMOUNT_ML = "amountMl"
        private const val FIELD_CREATED_AT = "createdAtMillis"
    }
}
