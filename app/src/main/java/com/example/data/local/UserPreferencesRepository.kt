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
    private fun recentResourceIdsKey(uid: String) = stringPreferencesKey("recent_resource_ids_$uid")

    private fun timerRunningKey(uid: String) = booleanPreferencesKey("timer_running_$uid")
    private fun timerModeKey(uid: String) = stringPreferencesKey("timer_mode_$uid")
    private fun timerSubjectKey(uid: String) = stringPreferencesKey("timer_subject_$uid")
    private fun timerChapterKey(uid: String) = stringPreferencesKey("timer_chapter_$uid")
    private fun timerTargetSecKey(uid: String) = intPreferencesKey("timer_target_sec_$uid")
    private fun timerAccumulatedSecKey(uid: String) = intPreferencesKey("timer_accumulated_sec_$uid")
    private fun timerStartedAtKey(uid: String) = longPreferencesKey("timer_started_at_$uid")

    private val lastActiveUidKey = stringPreferencesKey("last_active_uid")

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

    fun observeRecentResourceIds(uid: String): Flow<List<String>> =
        context.neetOsDataStore.data.map { prefs ->
            prefs[recentResourceIdsKey(uid)]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?: emptyList()
        }

    suspend fun recordRecentResource(uid: String, resourceId: String) {
        context.neetOsDataStore.edit { prefs ->
            val key = recentResourceIdsKey(uid)
            val current = prefs[key]
                ?.split(",")
                ?.filter { it.isNotBlank() && it != resourceId }
                .orEmpty()
            val updated = (listOf(resourceId) + current).take(12)
            prefs[key] = updated.joinToString(",")
        }
    }

    fun observeTimerState(uid: String): Flow<PersistedTimerState> =
        context.neetOsDataStore.data.map { prefs ->
            PersistedTimerState(
                running = prefs[timerRunningKey(uid)] ?: false,
                mode = prefs[timerModeKey(uid)] ?: "POMODORO",
                subject = prefs[timerSubjectKey(uid)] ?: "Biology",
                chapter = prefs[timerChapterKey(uid)] ?: "",
                targetDurationSeconds = prefs[timerTargetSecKey(uid)] ?: (25 * 60),
                accumulatedSeconds = prefs[timerAccumulatedSecKey(uid)] ?: 0,
                startedAtEpochMs = prefs[timerStartedAtKey(uid)] ?: 0L
            )
        }

    suspend fun saveTimerState(uid: String, state: PersistedTimerState) {
        context.neetOsDataStore.edit { prefs ->
            prefs[timerRunningKey(uid)] = state.running
            prefs[timerModeKey(uid)] = state.mode
            prefs[timerSubjectKey(uid)] = state.subject
            prefs[timerChapterKey(uid)] = state.chapter
            prefs[timerTargetSecKey(uid)] = state.targetDurationSeconds
            prefs[timerAccumulatedSecKey(uid)] = state.accumulatedSeconds
            prefs[timerStartedAtKey(uid)] = state.startedAtEpochMs
        }
    }
}
