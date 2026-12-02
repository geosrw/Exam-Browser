package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ExamPortal
import com.example.model.SecuritySettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.examDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "examguard_secure_prefs"
)

class ExamPreferencesRepository(private val context: Context) {

    private object Keys {
        val PROCTOR_PIN = stringPreferencesKey("proctor_pin")
        val LAST_URL = stringPreferencesKey("last_exam_url")
        val STUDENT_NAME = stringPreferencesKey("student_name")
        val ENABLE_SCREEN_PINNING = booleanPreferencesKey("enable_screen_pinning")
        val HIDE_SYSTEM_NAVIGATION = booleanPreferencesKey("hide_system_navigation")
        val BLOCK_SCREENSHOTS = booleanPreferencesKey("block_screenshots")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val LOCK_EXAM_DOMAIN = booleanPreferencesKey("lock_exam_domain")
        val BLOCK_COPY_PASTE = booleanPreferencesKey("block_copy_paste")
        val ALLOW_IN_PAGE_BACK = booleanPreferencesKey("allow_in_page_back")
        val ALERT_SOUND_VIBRATE = booleanPreferencesKey("alert_sound_vibrate")
        val CLEAR_CACHE_ON_EXIT = booleanPreferencesKey("clear_cache_on_exit")
        val EXAM_DURATION_MINUTES = intPreferencesKey("exam_duration_minutes")
        val ENABLE_TIMER = booleanPreferencesKey("enable_timer")
        val REQUIRE_PIN_FOR_SETTINGS = booleanPreferencesKey("require_pin_for_settings")
        val SAVED_PORTALS = stringPreferencesKey("saved_portals_v1")
    }

    val settingsFlow: Flow<SecuritySettings> = context.examDataStore.data.map { prefs ->
        SecuritySettings(
            proctorPin = prefs[Keys.PROCTOR_PIN] ?: SecuritySettings.DEFAULT_PROCTOR_PIN,
            enableScreenPinning = prefs[Keys.ENABLE_SCREEN_PINNING] ?: true,
            hideSystemNavigation = prefs[Keys.HIDE_SYSTEM_NAVIGATION] ?: true,
            blockScreenshots = prefs[Keys.BLOCK_SCREENSHOTS] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            lockExamDomain = prefs[Keys.LOCK_EXAM_DOMAIN] ?: true,
            blockCopyPaste = prefs[Keys.BLOCK_COPY_PASTE] ?: true,
            allowInPageBack = prefs[Keys.ALLOW_IN_PAGE_BACK] ?: false,
            alertSoundAndVibrate = prefs[Keys.ALERT_SOUND_VIBRATE] ?: true,
            clearCacheOnExit = prefs[Keys.CLEAR_CACHE_ON_EXIT] ?: true,
            examDurationMinutes = prefs[Keys.EXAM_DURATION_MINUTES] ?: 60,
            enableTimer = prefs[Keys.ENABLE_TIMER] ?: true,
            requirePinForSettings = prefs[Keys.REQUIRE_PIN_FOR_SETTINGS] ?: false
        )
    }

    val lastUrlFlow: Flow<String> = context.examDataStore.data.map { prefs ->
        prefs[Keys.LAST_URL] ?: ""
    }

    val studentNameFlow: Flow<String> = context.examDataStore.data.map { prefs ->
        prefs[Keys.STUDENT_NAME] ?: ""
    }

    val savedPortalsFlow: Flow<List<ExamPortal>> = context.examDataStore.data.map { prefs ->
        val raw = prefs[Keys.SAVED_PORTALS]
        if (raw == null) {
            defaultPortals()
        } else {
            deserializePortals(raw)
        }
    }

    suspend fun updateSettings(settings: SecuritySettings) {
        context.examDataStore.edit { prefs ->
            prefs[Keys.PROCTOR_PIN] = settings.proctorPin
            prefs[Keys.ENABLE_SCREEN_PINNING] = settings.enableScreenPinning
            prefs[Keys.HIDE_SYSTEM_NAVIGATION] = settings.hideSystemNavigation
            prefs[Keys.BLOCK_SCREENSHOTS] = settings.blockScreenshots
            prefs[Keys.KEEP_SCREEN_ON] = settings.keepScreenOn
            prefs[Keys.LOCK_EXAM_DOMAIN] = settings.lockExamDomain
            prefs[Keys.BLOCK_COPY_PASTE] = settings.blockCopyPaste
            prefs[Keys.ALLOW_IN_PAGE_BACK] = settings.allowInPageBack
            prefs[Keys.ALERT_SOUND_VIBRATE] = settings.alertSoundAndVibrate
            prefs[Keys.CLEAR_CACHE_ON_EXIT] = settings.clearCacheOnExit
            prefs[Keys.EXAM_DURATION_MINUTES] = settings.examDurationMinutes
            prefs[Keys.ENABLE_TIMER] = settings.enableTimer
            prefs[Keys.REQUIRE_PIN_FOR_SETTINGS] = settings.requirePinForSettings
        }
    }

    suspend fun saveLastInputs(url: String, studentName: String) {
        context.examDataStore.edit { prefs ->
            prefs[Keys.LAST_URL] = url
            prefs[Keys.STUDENT_NAME] = studentName
        }
    }

    suspend fun savePortals(portals: List<ExamPortal>) {
        context.examDataStore.edit { prefs ->
            prefs[Keys.SAVED_PORTALS] = serializePortals(portals)
        }
    }

    private fun serializePortals(portals: List<ExamPortal>): String {
        return portals.joinToString(separator = "\n") { portal ->
            val safeId = portal.id.replace("|", "").replace("\n", "")
            val safeName = portal.name.replace("|", " ").replace("\n", " ")
            val safeUrl = portal.url.replace("|", "").replace("\n", "")
            "$safeId|$safeName|$safeUrl"
        }
    }

    private fun deserializePortals(raw: String): List<ExamPortal> {
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size >= 3) {
                ExamPortal(id = parts[0], name = parts[1], url = parts[2])
            } else {
                null
            }
        }
    }

    private fun defaultPortals(): List<ExamPortal> = listOf(
        ExamPortal(
            id = "google_forms",
            name = "Google Forms Ujian",
            url = "https://docs.google.com/forms"
        ),
        ExamPortal(
            id = "quizizz",
            name = "Quizizz Join",
            url = "https://quizizz.com/join"
        ),
        ExamPortal(
            id = "moodle_demo",
            name = "Portal CBT Sekolah (LAN)",
            url = "http://192.168.1.100"
        )
    )
}
