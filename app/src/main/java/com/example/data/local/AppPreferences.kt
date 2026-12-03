package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "autoreply_settings")

data class AppSettings(
    val onboardingDone: Boolean = false,
    val emergencyStop: Boolean = false,
    val darkMode: Boolean = false,
    val appLanguage: String = "bn",
    val scheduleEnabled: Boolean = false,
    val scheduleStartHour: Int = 9,
    val scheduleEndHour: Int = 22,
    val sendAwayOutsideSchedule: Boolean = true,
    val hourlyReplyLimit: Int = 30,
    val dailyReplyLimit: Int = 250,
    val dailyTokenLimit: Int = 100_000,
    val followUpEnabled: Boolean = true,
    val useWhitelistOnly: Boolean = false,
    val greetingEnabled: Boolean = true
)

class AppPreferences(private val context: Context) {

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            onboardingDone = prefs[KEY_ONBOARDING_DONE] ?: false,
            emergencyStop = prefs[KEY_EMERGENCY_STOP] ?: false,
            darkMode = prefs[KEY_DARK_MODE] ?: false,
            appLanguage = prefs[KEY_APP_LANGUAGE] ?: "bn",
            scheduleEnabled = prefs[KEY_SCHEDULE_ENABLED] ?: false,
            scheduleStartHour = prefs[KEY_SCHEDULE_START] ?: 9,
            scheduleEndHour = prefs[KEY_SCHEDULE_END] ?: 22,
            sendAwayOutsideSchedule = prefs[KEY_AWAY_OUTSIDE] ?: true,
            hourlyReplyLimit = prefs[KEY_HOURLY_LIMIT] ?: 30,
            dailyReplyLimit = prefs[KEY_DAILY_LIMIT] ?: 250,
            dailyTokenLimit = prefs[KEY_DAILY_TOKEN_LIMIT] ?: 100_000,
            followUpEnabled = prefs[KEY_FOLLOWUP_ENABLED] ?: true,
            useWhitelistOnly = prefs[KEY_WHITELIST_ONLY] ?: false,
            greetingEnabled = prefs[KEY_GREETING_ENABLED] ?: true
        )
    }

    suspend fun getSnapshot(): AppSettings = settingsFlow.first()

    suspend fun setOnboardingDone(done: Boolean) {
        context.dataStore.edit { it[KEY_ONBOARDING_DONE] = done }
    }

    suspend fun setEmergencyStop(stopped: Boolean) {
        context.dataStore.edit { it[KEY_EMERGENCY_STOP] = stopped }
    }

    suspend fun toggleEmergencyStop(): Boolean {
        var newValue = false
        context.dataStore.edit { prefs ->
            newValue = !(prefs[KEY_EMERGENCY_STOP] ?: false)
            prefs[KEY_EMERGENCY_STOP] = newValue
        }
        return newValue
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[KEY_DARK_MODE] = enabled }
    }

    suspend fun setAppLanguage(lang: String) {
        context.dataStore.edit { it[KEY_APP_LANGUAGE] = lang }
    }

    suspend fun updateSchedule(enabled: Boolean, startHour: Int, endHour: Int, sendAway: Boolean) {
        context.dataStore.edit {
            it[KEY_SCHEDULE_ENABLED] = enabled
            it[KEY_SCHEDULE_START] = startHour
            it[KEY_SCHEDULE_END] = endHour
            it[KEY_AWAY_OUTSIDE] = sendAway
        }
    }

    suspend fun updateLimits(hourly: Int, daily: Int, dailyTokens: Int) {
        context.dataStore.edit {
            it[KEY_HOURLY_LIMIT] = hourly.coerceAtLeast(1)
            it[KEY_DAILY_LIMIT] = daily.coerceAtLeast(1)
            it[KEY_DAILY_TOKEN_LIMIT] = dailyTokens.coerceAtLeast(1000)
        }
    }

    suspend fun setFollowUpEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_FOLLOWUP_ENABLED] = enabled }
    }

    suspend fun setWhitelistOnly(enabled: Boolean) {
        context.dataStore.edit { it[KEY_WHITELIST_ONLY] = enabled }
    }

    suspend fun setGreetingEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_GREETING_ENABLED] = enabled }
    }

    suspend fun clearAll() {
        context.dataStore.edit { it.clear() }
    }

    companion object {
        private val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        private val KEY_EMERGENCY_STOP = booleanPreferencesKey("emergency_stop")
        private val KEY_DARK_MODE = booleanPreferencesKey("dark_mode")
        private val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
        private val KEY_SCHEDULE_ENABLED = booleanPreferencesKey("schedule_enabled")
        private val KEY_SCHEDULE_START = intPreferencesKey("schedule_start_hour")
        private val KEY_SCHEDULE_END = intPreferencesKey("schedule_end_hour")
        private val KEY_AWAY_OUTSIDE = booleanPreferencesKey("send_away_outside_schedule")
        private val KEY_HOURLY_LIMIT = intPreferencesKey("hourly_reply_limit")
        private val KEY_DAILY_LIMIT = intPreferencesKey("daily_reply_limit")
        private val KEY_DAILY_TOKEN_LIMIT = intPreferencesKey("daily_token_limit")
        private val KEY_FOLLOWUP_ENABLED = booleanPreferencesKey("followup_enabled")
        private val KEY_WHITELIST_ONLY = booleanPreferencesKey("whitelist_only")
        private val KEY_GREETING_ENABLED = booleanPreferencesKey("greeting_enabled")
    }
}
