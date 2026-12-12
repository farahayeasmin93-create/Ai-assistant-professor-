package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore by preferencesDataStore(name = "jarvis_preferences")

data class JarvisSettings(
    val language: AssistantLanguage = AssistantLanguage.ENGLISH,
    val darkMode: Boolean = true,
    val wakeWordEnabled: Boolean = false,
    val autoSpeakReplies: Boolean = true,
    val autoScrollIntervalSec: Int = 12,
    val targetVideoPlatform: VideoPlatform = VideoPlatform.YOUTUBE_SHORTS
)

class JarvisPreferences(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val WAKE_WORD = booleanPreferencesKey("wake_word_enabled")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_replies")
        val SCROLL_INTERVAL = intPreferencesKey("auto_scroll_interval_sec")
        val VIDEO_PLATFORM = stringPreferencesKey("target_video_platform")
    }

    val settingsFlow: Flow<JarvisSettings> = context.jarvisDataStore.data.map { prefs ->
        val langCode = prefs[Keys.LANGUAGE] ?: AssistantLanguage.ENGLISH.code
        val platformId = prefs[Keys.VIDEO_PLATFORM] ?: VideoPlatform.YOUTUBE_SHORTS.id
        JarvisSettings(
            language = AssistantLanguage.entries.firstOrNull { it.code == langCode }
                ?: AssistantLanguage.ENGLISH,
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            wakeWordEnabled = prefs[Keys.WAKE_WORD] ?: false,
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK] ?: true,
            autoScrollIntervalSec = (prefs[Keys.SCROLL_INTERVAL] ?: 12).coerceIn(4, 60),
            targetVideoPlatform = VideoPlatform.entries.firstOrNull { it.id == platformId }
                ?: VideoPlatform.YOUTUBE_SHORTS
        )
    }

    suspend fun setLanguage(language: AssistantLanguage) {
        context.jarvisDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.WAKE_WORD] = enabled }
    }

    suspend fun setAutoSpeakReplies(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setAutoScrollInterval(seconds: Int) {
        context.jarvisDataStore.edit { it[Keys.SCROLL_INTERVAL] = seconds.coerceIn(4, 60) }
    }

    suspend fun setTargetVideoPlatform(platform: VideoPlatform) {
        context.jarvisDataStore.edit { it[Keys.VIDEO_PLATFORM] = platform.id }
    }
}
