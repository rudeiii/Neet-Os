package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.neetOsDataStore: DataStore<Preferences> by preferencesDataStore(name = "neet_os_prefs")

data class PersistedTimerState(
    val running: Boolean = false,
    val mode: String = "POMODORO",
    val subject: String = "Biology",
    val chapter: String = "",
    val targetDurationSeconds: Int = 25 * 60,
    val accumulatedSeconds: Int = 0,
    val startedAtEpochMs: Long = 0L
)

class UserPreferencesRepository(private val context: Context) {

    private fun themeKey(uid: String) = stringPreferencesKey("theme_pref_$uid")
    private val lastActiveUidKey = stringPreferencesKey("last_active_uid")
    private val recentResourceIdsKey = stringPreferencesKey("recent_resource_ids")

    private val timerRunningKey = booleanPreferencesKey("timer_running")
    private val timerModeKey = stringPreferencesKey("timer_mode")
    private val timerSubjectKey = stringPreferencesKey("timer_subject")
    private val timerChapterKey = stringPreferencesKey("timer_chapter")
    private val timerTargetSecKey = intPreferencesKey("timer_target_sec")
    private val timerAccumulatedSecKey = intPreferencesKey("timer_accumulated_sec")
    private val timerStartedAtKey = longPreferencesKey("timer_started_at")

    fun observeThemePreference(uid: String?): Flow<ThemePreference> =
        context.neetOsDataStore.data.map { prefs ->
            val effectiveUid = uid ?: prefs[lastActiveUidKey]
            val raw = if (!effectiveUid.isNullOrBlank()) prefs[themeKey(effectiveUid)] else null
            // New users default to Light Green per specification
            ThemePreference.fromString(raw)
        }

    suspend fun setThemePreference(uid: String, preference: ThemePreference) {
        context.neetOsDataStore.edit { prefs ->
            prefs[themeKey(uid)] = preference.name
            prefs[lastActiveUidKey] = uid
        }
    }

    suspend fun setLastActiveUid(uid: String) {
        context.neetOsDataStore.edit { prefs ->
            prefs[lastActiveUidKey] = uid
        }
    }

    fun observeRecentResourceIds(): Flow<List<String>> =
        context.neetOsDataStore.data.map { prefs ->
            prefs[recentResourceIdsKey]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?: emptyList()
        }

    suspend fun recordRecentResource(resourceId: String) {
        context.neetOsDataStore.edit { prefs ->
            val current = prefs[recentResourceIdsKey]
                ?.split(",")
                ?.filter { it.isNotBlank() && it != resourceId }
                .orEmpty()
            val updated = (listOf(resourceId) + current).take(12)
            prefs[recentResourceIdsKey] = updated.joinToString(",")
        }
    }

    fun observeTimerState(): Flow<PersistedTimerState> =
        context.neetOsDataStore.data.map { prefs ->
            PersistedTimerState(
                running = prefs[timerRunningKey] ?: false,
                mode = prefs[timerModeKey] ?: "POMODORO",
                subject = prefs[timerSubjectKey] ?: "Biology",
                chapter = prefs[timerChapterKey] ?: "",
                targetDurationSeconds = prefs[timerTargetSecKey] ?: (25 * 60),
                accumulatedSeconds = prefs[timerAccumulatedSecKey] ?: 0,
                startedAtEpochMs = prefs[timerStartedAtKey] ?: 0L
            )
        }

    suspend fun saveTimerState(state: PersistedTimerState) {
        context.neetOsDataStore.edit { prefs ->
            prefs[timerRunningKey] = state.running
            prefs[timerModeKey] = state.mode
            prefs[timerSubjectKey] = state.subject
            prefs[timerChapterKey] = state.chapter
            prefs[timerTargetSecKey] = state.targetDurationSeconds
            prefs[timerAccumulatedSecKey] = state.accumulatedSeconds
            prefs[timerStartedAtKey] = state.startedAtEpochMs
        }
    }
}
