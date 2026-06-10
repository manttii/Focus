package com.example.focus.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "focus_settings")

class FocusDataStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        private val KEY_CUSTOM_APP_NAMES = stringPreferencesKey("custom_app_names")
        private val KEY_HIDDEN_APPS = stringSetPreferencesKey("hidden_apps")
        private val KEY_BLOCKED_APPS = stringSetPreferencesKey("blocked_apps")
        private val KEY_GRAYSCALE_APPS = stringSetPreferencesKey("grayscale_apps")
        private val KEY_TIME_LIMITS = stringPreferencesKey("time_limits")
        private val KEY_FOCUS_SCHEDULES = stringPreferencesKey("focus_schedules")
        private val KEY_THEME_NAME = stringPreferencesKey("theme_name")
        private val KEY_FONT_SIZE_SCALE = floatPreferencesKey("font_size_scale")

        // Overtime tracking — persists which apps hit their daily limit today
        private val KEY_OVERTIME_DATE = stringPreferencesKey("overtime_date")
        private val KEY_OVERTIME_APPS = stringSetPreferencesKey("overtime_apps")

        // Phone modes & Focus timer keys
        private val KEY_PHONE_MODE = stringPreferencesKey("phone_mode")
        private val KEY_FOCUS_END_TIME = longPreferencesKey("focus_end_time")

        // Clock format key
        private val KEY_IS_24_HOUR = booleanPreferencesKey("is_24_hour")
    }

    // ─── Flows ──────────────────────────────────────────────────────────────

    val customAppNamesFlow: Flow<Map<String, String>> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { preferences ->
            val jsonStr = preferences[KEY_CUSTOM_APP_NAMES] ?: "{}"
            try {
                json.decodeFromString<Map<String, String>>(jsonStr)
            } catch (e: Exception) {
                emptyMap()
            }
        }

    val hiddenAppsFlow: Flow<Set<String>> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { preferences ->
            preferences[KEY_HIDDEN_APPS] ?: emptySet()
        }

    val blockedAppsFlow: Flow<Set<String>> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { preferences ->
            preferences[KEY_BLOCKED_APPS] ?: emptySet()
        }

    val grayscaleAppsFlow: Flow<Set<String>> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { preferences ->
            preferences[KEY_GRAYSCALE_APPS] ?: emptySet()
        }

    val timeLimitsFlow: Flow<Map<String, Int>> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { preferences ->
            val jsonStr = preferences[KEY_TIME_LIMITS] ?: "{}"
            try {
                json.decodeFromString<Map<String, Int>>(jsonStr)
            } catch (e: Exception) {
                emptyMap()
            }
        }

    val focusSchedulesFlow: Flow<List<FocusSchedule>> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { preferences ->
            val jsonStr = preferences[KEY_FOCUS_SCHEDULES] ?: "[]"
            try {
                json.decodeFromString<List<FocusSchedule>>(jsonStr)
            } catch (e: Exception) {
                emptyList()
            }
        }

    val themeNameFlow: Flow<String> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { preferences ->
            preferences[KEY_THEME_NAME] ?: "Charcoal"
        }

    val fontSizeScaleFlow: Flow<Float> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { preferences ->
            preferences[KEY_FONT_SIZE_SCALE] ?: 1.0f
        }

    val phoneModeFlow: Flow<String> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { preferences ->
            preferences[KEY_PHONE_MODE] ?: "NORMAL"
        }

    val is24HourFlow: Flow<Boolean> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { preferences ->
            preferences[KEY_IS_24_HOUR] ?: false
        }

    val focusEndTimeFlow: Flow<Long> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { preferences ->
            preferences[KEY_FOCUS_END_TIME] ?: 0L
        }

    /** Emits the set of packages that have exceeded their daily limit today. */
    val overtimeAppsFlow: Flow<Set<String>> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { preferences ->
            val storedDate = preferences[KEY_OVERTIME_DATE] ?: ""
            val today = todayDateString()
            if (storedDate == today) {
                preferences[KEY_OVERTIME_APPS] ?: emptySet()
            } else {
                // New day — return empty (will be cleaned up on next write)
                emptySet()
            }
        }

    // ─── Helpers ────────────────────────────────────────────────────────────

    private fun todayDateString(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    // ─── Write Methods ───────────────────────────────────────────────────────

    suspend fun setCustomAppName(packageName: String, customName: String) {
        context.dataStore.edit { preferences ->
            val currentMap = customAppNamesFlow.first().toMutableMap()
            if (customName.isBlank()) {
                currentMap.remove(packageName)
            } else {
                currentMap[packageName] = customName
            }
            preferences[KEY_CUSTOM_APP_NAMES] = json.encodeToString(currentMap)
        }
    }

    suspend fun setAppHidden(packageName: String, hidden: Boolean) {
        context.dataStore.edit { preferences ->
            val currentSet = preferences[KEY_HIDDEN_APPS]?.toMutableSet() ?: mutableSetOf()
            if (hidden) currentSet.add(packageName) else currentSet.remove(packageName)
            preferences[KEY_HIDDEN_APPS] = currentSet
        }
    }

    suspend fun setAppBlocked(packageName: String, blocked: Boolean) {
        context.dataStore.edit { preferences ->
            val currentSet = preferences[KEY_BLOCKED_APPS]?.toMutableSet() ?: mutableSetOf()
            if (blocked) currentSet.add(packageName) else currentSet.remove(packageName)
            preferences[KEY_BLOCKED_APPS] = currentSet
        }
    }

    suspend fun setAppGrayscale(packageName: String, grayscale: Boolean) {
        context.dataStore.edit { preferences ->
            val currentSet = preferences[KEY_GRAYSCALE_APPS]?.toMutableSet() ?: mutableSetOf()
            if (grayscale) currentSet.add(packageName) else currentSet.remove(packageName)
            preferences[KEY_GRAYSCALE_APPS] = currentSet
        }
    }

    suspend fun setAppTimeLimit(packageName: String, limitInMinutes: Int) {
        context.dataStore.edit { preferences ->
            val currentLimits = timeLimitsFlow.first().toMutableMap()
            if (limitInMinutes <= 0) {
                currentLimits.remove(packageName)
            } else {
                currentLimits[packageName] = limitInMinutes
            }
            preferences[KEY_TIME_LIMITS] = json.encodeToString(currentLimits)
        }
    }

    suspend fun saveFocusSchedule(schedule: FocusSchedule) {
        context.dataStore.edit { preferences ->
            val currentSchedules = focusSchedulesFlow.first().toMutableList()
            val index = currentSchedules.indexOfFirst { it.id == schedule.id }
            if (index >= 0) {
                currentSchedules[index] = schedule
            } else {
                currentSchedules.add(schedule)
            }
            preferences[KEY_FOCUS_SCHEDULES] = json.encodeToString(currentSchedules)
        }
    }

    suspend fun deleteFocusSchedule(scheduleId: String) {
        context.dataStore.edit { preferences ->
            val currentSchedules = focusSchedulesFlow.first().toMutableList()
            currentSchedules.removeAll { it.id == scheduleId }
            preferences[KEY_FOCUS_SCHEDULES] = json.encodeToString(currentSchedules)
        }
    }

    suspend fun setThemeName(themeName: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_THEME_NAME] = themeName
        }
    }

    suspend fun setFontSizeScale(scale: Float) {
        context.dataStore.edit { preferences ->
            preferences[KEY_FONT_SIZE_SCALE] = scale
        }
    }

    suspend fun setPhoneMode(mode: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_PHONE_MODE] = mode
        }
    }

    suspend fun setIs24Hour(is24Hour: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_IS_24_HOUR] = is24Hour
        }
    }

    suspend fun setFocusEndTime(endTime: Long) {
        context.dataStore.edit { preferences ->
            preferences[KEY_FOCUS_END_TIME] = endTime
        }
    }

    /**
     * Marks [packageName] as having exceeded its time limit for today.
     * Automatically clears stale overtime data from previous days.
     */
    suspend fun setAppOvertime(packageName: String) {
        val today = todayDateString()
        context.dataStore.edit { preferences ->
            val storedDate = preferences[KEY_OVERTIME_DATE] ?: ""
            val currentOvertimeApps = if (storedDate == today) {
                preferences[KEY_OVERTIME_APPS]?.toMutableSet() ?: mutableSetOf()
            } else {
                // New day — clear all previous overtime data
                mutableSetOf()
            }
            currentOvertimeApps.add(packageName)
            preferences[KEY_OVERTIME_DATE] = today
            preferences[KEY_OVERTIME_APPS] = currentOvertimeApps
        }
    }

    /**
     * Clears overtime apps if the stored date doesn't match [today].
     * Call this once per accessibility event cycle to handle midnight rollover.
     */
    suspend fun clearOvertimeAppsIfNewDay(today: String) {
        val prefs = context.dataStore.data.first()
        val storedDate = prefs[KEY_OVERTIME_DATE] ?: ""
        if (storedDate != today && storedDate.isNotEmpty()) {
            context.dataStore.edit { preferences ->
                preferences[KEY_OVERTIME_DATE] = today
                preferences[KEY_OVERTIME_APPS] = emptySet()
            }
        }
    }
}
