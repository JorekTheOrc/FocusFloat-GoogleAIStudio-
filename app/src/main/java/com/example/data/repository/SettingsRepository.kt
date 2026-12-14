package com.example.data.repository

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import com.example.data.local.TagCodec
import com.example.data.model.SoundSourceType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "focus_float_settings")

@Immutable
data class AppSettings(
    val overlayAlpha: Float = 0.92f,
    val overlayScale: Float = 1.0f,
    val autoStartBreakAfterWork: Boolean = false,
    val autoStartWorkAfterBreak: Boolean = false,
    val autoShowOverlay: Boolean = true,
    val soundSourceType: SoundSourceType = SoundSourceType.SYSTEM_ALARM,
    val customSoundUri: String? = null,
    val customSoundName: String? = null,
    val workDurationMinutes: Int = 25,
    val breakDurationMinutes: Int = 5,
    val workTitle: String = "Focus Session",
    val breakTitle: String = "Перерыв",
    val sessionDescription: String = "",
    val sessionTags: List<String> = emptyList(),
    val overlayX: Int = 36,
    val overlayY: Int = 220,
    val lastNonWorkSinceMillis: Long = 0L,
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val OVERLAY_ALPHA = floatPreferencesKey("overlay_alpha")
        val OVERLAY_SCALE = floatPreferencesKey("overlay_scale")
        val AUTO_START_BREAK = booleanPreferencesKey("auto_start_break")
        val AUTO_START_WORK = booleanPreferencesKey("auto_start_work")
        val AUTO_SHOW_OVERLAY = booleanPreferencesKey("auto_show_overlay")
        val SOUND_SOURCE_TYPE = stringPreferencesKey("sound_source_type")
        val CUSTOM_SOUND_URI = stringPreferencesKey("custom_sound_uri")
        val CUSTOM_SOUND_NAME = stringPreferencesKey("custom_sound_name")
        val WORK_DURATION_MINUTES = intPreferencesKey("work_duration_minutes")
        val BREAK_DURATION_MINUTES = intPreferencesKey("break_duration_minutes")
        val WORK_TITLE = stringPreferencesKey("work_title")
        val BREAK_TITLE = stringPreferencesKey("break_title")
        val SESSION_DESCRIPTION = stringPreferencesKey("session_description")
        val SESSION_TAGS = stringPreferencesKey("session_tags")
        val OVERLAY_X = intPreferencesKey("overlay_x")
        val OVERLAY_Y = intPreferencesKey("overlay_y")
        val LAST_NON_WORK_SINCE = androidx.datastore.preferences.core.longPreferencesKey("last_non_work_since")
    }

    private val defaultWorkTitle = context.getString(R.string.default_work_title)
    private val defaultBreakTitle = context.getString(R.string.default_break_title)

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            overlayAlpha = (prefs[Keys.OVERLAY_ALPHA] ?: 0.92f).coerceIn(0.10f, 1.0f),
            overlayScale = (prefs[Keys.OVERLAY_SCALE] ?: 1.0f).coerceIn(0.70f, 1.45f),
            autoStartBreakAfterWork = prefs[Keys.AUTO_START_BREAK] ?: false,
            autoStartWorkAfterBreak = prefs[Keys.AUTO_START_WORK] ?: false,
            autoShowOverlay = prefs[Keys.AUTO_SHOW_OVERLAY] ?: true,
            soundSourceType = prefs[Keys.SOUND_SOURCE_TYPE]?.let { raw ->
                runCatching { SoundSourceType.valueOf(raw) }.getOrDefault(SoundSourceType.SYSTEM_ALARM)
            } ?: SoundSourceType.SYSTEM_ALARM,
            customSoundUri = prefs[Keys.CUSTOM_SOUND_URI],
            customSoundName = prefs[Keys.CUSTOM_SOUND_NAME],
            workDurationMinutes = (prefs[Keys.WORK_DURATION_MINUTES] ?: 25).coerceIn(1, 180),
            breakDurationMinutes = (prefs[Keys.BREAK_DURATION_MINUTES] ?: 5).coerceIn(1, 90),
            workTitle = prefs[Keys.WORK_TITLE]?.takeIf { it.isNotBlank() } ?: defaultWorkTitle,
            breakTitle = prefs[Keys.BREAK_TITLE]?.takeIf { it.isNotBlank() } ?: defaultBreakTitle,
            sessionDescription = prefs[Keys.SESSION_DESCRIPTION] ?: "",
            sessionTags = TagCodec.decode(prefs[Keys.SESSION_TAGS]),
            overlayX = prefs[Keys.OVERLAY_X] ?: 36,
            overlayY = prefs[Keys.OVERLAY_Y] ?: 220,
            lastNonWorkSinceMillis = prefs[Keys.LAST_NON_WORK_SINCE] ?: 0L,
        )
    }

    suspend fun setOverlayAlpha(alpha: Float) {
        context.settingsDataStore.edit { it[Keys.OVERLAY_ALPHA] = alpha.coerceIn(0.10f, 1.0f) }
    }

    suspend fun setOverlayScale(scale: Float) {
        context.settingsDataStore.edit { it[Keys.OVERLAY_SCALE] = scale.coerceIn(0.70f, 1.45f) }
    }

    suspend fun setAutoStartBreakAfterWork(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_START_BREAK] = enabled }
    }

    suspend fun setAutoStartWorkAfterBreak(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_START_WORK] = enabled }
    }

    suspend fun setAutoShowOverlay(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_SHOW_OVERLAY] = enabled }
    }

    suspend fun setSoundSourceType(type: SoundSourceType) {
        context.settingsDataStore.edit { it[Keys.SOUND_SOURCE_TYPE] = type.name }
    }

    suspend fun setCustomSound(uri: String?, name: String?) {
        context.settingsDataStore.edit { prefs ->
            if (uri != null) {
                prefs[Keys.CUSTOM_SOUND_URI] = uri
                prefs[Keys.SOUND_SOURCE_TYPE] = SoundSourceType.CUSTOM_URI.name
            } else {
                prefs.remove(Keys.CUSTOM_SOUND_URI)
            }
            if (name != null) {
                prefs[Keys.CUSTOM_SOUND_NAME] = name
            } else {
                prefs.remove(Keys.CUSTOM_SOUND_NAME)
            }
        }
    }

    suspend fun setIntervalConfiguration(
        workMinutes: Int,
        breakMinutes: Int,
        workTitle: String,
        breakTitle: String,
    ) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.WORK_DURATION_MINUTES] = workMinutes.coerceIn(1, 180)
            prefs[Keys.BREAK_DURATION_MINUTES] = breakMinutes.coerceIn(1, 90)
            prefs[Keys.WORK_TITLE] = workTitle.trim().ifEmpty { defaultWorkTitle }
            prefs[Keys.BREAK_TITLE] = breakTitle.trim().ifEmpty { defaultBreakTitle }
        }
    }

    suspend fun setSessionNotes(description: String, tags: List<String>) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SESSION_DESCRIPTION] = description.trim()
            prefs[Keys.SESSION_TAGS] = TagCodec.encode(tags)
        }
    }

    suspend fun setOverlayPosition(x: Int, y: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.OVERLAY_X] = x
            prefs[Keys.OVERLAY_Y] = y
        }
    }

    suspend fun setLastNonWorkSince(timestampMillis: Long) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.LAST_NON_WORK_SINCE] = timestampMillis.coerceAtLeast(0L)
        }
    }

    suspend fun restoreAll(settings: AppSettings) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.OVERLAY_ALPHA] = settings.overlayAlpha.coerceIn(0.10f, 1.0f)
            prefs[Keys.OVERLAY_SCALE] = settings.overlayScale.coerceIn(0.70f, 1.45f)
            prefs[Keys.AUTO_START_BREAK] = settings.autoStartBreakAfterWork
            prefs[Keys.AUTO_START_WORK] = settings.autoStartWorkAfterBreak
            prefs[Keys.AUTO_SHOW_OVERLAY] = settings.autoShowOverlay
            prefs[Keys.SOUND_SOURCE_TYPE] = settings.soundSourceType.name
            if (settings.customSoundUri != null) {
                prefs[Keys.CUSTOM_SOUND_URI] = settings.customSoundUri
            } else {
                prefs.remove(Keys.CUSTOM_SOUND_URI)
            }
            if (settings.customSoundName != null) {
                prefs[Keys.CUSTOM_SOUND_NAME] = settings.customSoundName
            } else {
                prefs.remove(Keys.CUSTOM_SOUND_NAME)
            }
            prefs[Keys.WORK_DURATION_MINUTES] = settings.workDurationMinutes.coerceIn(1, 180)
            prefs[Keys.BREAK_DURATION_MINUTES] = settings.breakDurationMinutes.coerceIn(1, 90)
            prefs[Keys.WORK_TITLE] = settings.workTitle.trim().ifEmpty { defaultWorkTitle }
            prefs[Keys.BREAK_TITLE] = settings.breakTitle.trim().ifEmpty { defaultBreakTitle }
            prefs[Keys.SESSION_DESCRIPTION] = settings.sessionDescription.trim()
            prefs[Keys.SESSION_TAGS] = TagCodec.encode(settings.sessionTags)
            prefs[Keys.OVERLAY_X] = settings.overlayX
            prefs[Keys.OVERLAY_Y] = settings.overlayY
            prefs[Keys.LAST_NON_WORK_SINCE] = settings.lastNonWorkSinceMillis.coerceAtLeast(0L)
        }
    }
}
