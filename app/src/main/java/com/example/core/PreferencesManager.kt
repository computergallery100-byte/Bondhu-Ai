package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.bondhuDataStore: DataStore<Preferences> by preferencesDataStore(name = "bondhu_preferences")

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val isGuestMode: Boolean = false,
    val language: String = "bn", // Default: Bengali ("bn"), secondary: English ("en")
    val themeMode: ThemeMode = ThemeMode.DARK,
    val voiceLanguage: String = "bn-BD", // "bn-BD" or "en-US"
    val speechRate: Float = 1.0f,
    val mediaUploadConsentAccepted: Boolean = false
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val GUEST_MODE = booleanPreferencesKey("guest_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val VOICE_LANGUAGE = stringPreferencesKey("voice_language")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val MEDIA_CONSENT = booleanPreferencesKey("media_upload_consent")
    }

    val preferencesFlow: Flow<UserPreferences> = context.bondhuDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserPreferences(
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                isGuestMode = prefs[Keys.GUEST_MODE] ?: false,
                language = prefs[Keys.LANGUAGE] ?: "bn",
                themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE]),
                voiceLanguage = prefs[Keys.VOICE_LANGUAGE] ?: "bn-BD",
                speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
                mediaUploadConsentAccepted = prefs[Keys.MEDIA_CONSENT] ?: false
            )
        }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.bondhuDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setGuestMode(guest: Boolean) {
        context.bondhuDataStore.edit { it[Keys.GUEST_MODE] = guest }
    }

    suspend fun setLanguage(language: String) {
        val safe = if (language == "en") "en" else "bn"
        context.bondhuDataStore.edit { it[Keys.LANGUAGE] = safe }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.bondhuDataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun setVoiceLanguage(localeTag: String) {
        val safe = if (localeTag == "en-US") "en-US" else "bn-BD"
        context.bondhuDataStore.edit { it[Keys.VOICE_LANGUAGE] = safe }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.bondhuDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setMediaUploadConsentAccepted(accepted: Boolean) {
        context.bondhuDataStore.edit { it[Keys.MEDIA_CONSENT] = accepted }
    }
}
