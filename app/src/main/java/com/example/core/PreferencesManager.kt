package com.example.core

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

private val Context.studyXDataStore: DataStore<Preferences> by preferencesDataStore(name = "studyx_prefs")

data class PomodoroPersistedState(
    val phase: String = "STUDY",
    val running: Boolean = false,
    val targetEndEpochMs: Long = 0L,
    val remainingSeconds: Int = 25 * 60,
    val completedStudyCount: Int = 0,
    val studyMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val activeSessionToken: String = "",
    val recordedSessionToken: String = "",
    val subject: String = "Physics",
    val chapterName: String = ""
)

data class NotificationPreferences(
    val studyRemindersEnabled: Boolean = true,
    val habitRemindersEnabled: Boolean = true,
    val revisionRemindersEnabled: Boolean = true,
    val examCountdownEnabled: Boolean = true,
    val reminderHour: Int = 19,
    val reminderMinute: Int = 0
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_pref")

        val POMO_PHASE = stringPreferencesKey("pomo_phase")
        val POMO_RUNNING = booleanPreferencesKey("pomo_running")
        val POMO_TARGET_END_MS = longPreferencesKey("pomo_target_end_ms")
        val POMO_REMAINING_SEC = intPreferencesKey("pomo_remaining_sec")
        val POMO_COMPLETED_COUNT = intPreferencesKey("pomo_completed_count")
        val POMO_STUDY_MIN = intPreferencesKey("pomo_study_min")
        val POMO_SHORT_MIN = intPreferencesKey("pomo_short_min")
        val POMO_LONG_MIN = intPreferencesKey("pomo_long_min")
        val POMO_ACTIVE_TOKEN = stringPreferencesKey("pomo_active_token")
        val POMO_RECORDED_TOKEN = stringPreferencesKey("pomo_recorded_token")
        val POMO_SUBJECT = stringPreferencesKey("pomo_subject")
        val POMO_CHAPTER = stringPreferencesKey("pomo_chapter")

        val NOTIF_STUDY = booleanPreferencesKey("notif_study")
        val NOTIF_HABIT = booleanPreferencesKey("notif_habit")
        val NOTIF_REVISION = booleanPreferencesKey("notif_revision")
        val NOTIF_EXAM = booleanPreferencesKey("notif_exam")
        val NOTIF_HOUR = intPreferencesKey("notif_hour")
        val NOTIF_MINUTE = intPreferencesKey("notif_minute")
    }

    val themePreference: Flow<ThemePreference> = context.studyXDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME] ?: ThemePreference.SYSTEM.name
        ThemePreference.entries.firstOrNull { it.name == raw } ?: ThemePreference.SYSTEM
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        context.studyXDataStore.edit { it[Keys.THEME] = preference.name }
    }

    val pomodoroState: Flow<PomodoroPersistedState> = context.studyXDataStore.data.map { prefs ->
        PomodoroPersistedState(
            phase = prefs[Keys.POMO_PHASE] ?: "STUDY",
            running = prefs[Keys.POMO_RUNNING] ?: false,
            targetEndEpochMs = prefs[Keys.POMO_TARGET_END_MS] ?: 0L,
            remainingSeconds = prefs[Keys.POMO_REMAINING_SEC] ?: (25 * 60),
            completedStudyCount = prefs[Keys.POMO_COMPLETED_COUNT] ?: 0,
            studyMinutes = prefs[Keys.POMO_STUDY_MIN] ?: 25,
            shortBreakMinutes = prefs[Keys.POMO_SHORT_MIN] ?: 5,
            longBreakMinutes = prefs[Keys.POMO_LONG_MIN] ?: 15,
            activeSessionToken = prefs[Keys.POMO_ACTIVE_TOKEN] ?: "",
            recordedSessionToken = prefs[Keys.POMO_RECORDED_TOKEN] ?: "",
            subject = prefs[Keys.POMO_SUBJECT] ?: "Physics",
            chapterName = prefs[Keys.POMO_CHAPTER] ?: ""
        )
    }

    suspend fun savePomodoroState(state: PomodoroPersistedState) {
        context.studyXDataStore.edit { prefs ->
            prefs[Keys.POMO_PHASE] = state.phase
            prefs[Keys.POMO_RUNNING] = state.running
            prefs[Keys.POMO_TARGET_END_MS] = state.targetEndEpochMs
            prefs[Keys.POMO_REMAINING_SEC] = state.remainingSeconds
            prefs[Keys.POMO_COMPLETED_COUNT] = state.completedStudyCount
            prefs[Keys.POMO_STUDY_MIN] = state.studyMinutes
            prefs[Keys.POMO_SHORT_MIN] = state.shortBreakMinutes
            prefs[Keys.POMO_LONG_MIN] = state.longBreakMinutes
            prefs[Keys.POMO_ACTIVE_TOKEN] = state.activeSessionToken
            prefs[Keys.POMO_RECORDED_TOKEN] = state.recordedSessionToken
            prefs[Keys.POMO_SUBJECT] = state.subject
            prefs[Keys.POMO_CHAPTER] = state.chapterName
        }
    }

    val notificationPreferences: Flow<NotificationPreferences> = context.studyXDataStore.data.map { prefs ->
        NotificationPreferences(
            studyRemindersEnabled = prefs[Keys.NOTIF_STUDY] ?: true,
            habitRemindersEnabled = prefs[Keys.NOTIF_HABIT] ?: true,
            revisionRemindersEnabled = prefs[Keys.NOTIF_REVISION] ?: true,
            examCountdownEnabled = prefs[Keys.NOTIF_EXAM] ?: true,
            reminderHour = prefs[Keys.NOTIF_HOUR] ?: 19,
            reminderMinute = prefs[Keys.NOTIF_MINUTE] ?: 0
        )
    }

    suspend fun saveNotificationPreferences(np: NotificationPreferences) {
        context.studyXDataStore.edit { prefs ->
            prefs[Keys.NOTIF_STUDY] = np.studyRemindersEnabled
            prefs[Keys.NOTIF_HABIT] = np.habitRemindersEnabled
            prefs[Keys.NOTIF_REVISION] = np.revisionRemindersEnabled
            prefs[Keys.NOTIF_EXAM] = np.examCountdownEnabled
            prefs[Keys.NOTIF_HOUR] = np.reminderHour
            prefs[Keys.NOTIF_MINUTE] = np.reminderMinute
        }
    }
}
