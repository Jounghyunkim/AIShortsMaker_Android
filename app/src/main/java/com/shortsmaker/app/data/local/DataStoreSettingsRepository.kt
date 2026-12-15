package com.shortsmaker.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.shortsmaker.app.BuildConfig
import com.shortsmaker.app.domain.model.AiSettings
import com.shortsmaker.app.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "shortsmaker_settings")

@Singleton
class DataStoreSettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : SettingsRepository {

    private object Keys {
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val TEXT_MODEL = stringPreferencesKey("text_model")
        val IMAGE_MODEL = stringPreferencesKey("image_model")
        val TTS_SPEECH_RATE = floatPreferencesKey("tts_speech_rate")
    }

    override fun observeSettings(): Flow<AiSettings> = context.settingsDataStore.data.map { prefs ->
        AiSettings(
            geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: BuildConfig.DEFAULT_GEMINI_API_KEY,
            textModel = prefs[Keys.TEXT_MODEL] ?: AiSettings.DEFAULT_TEXT_MODEL,
            imageModel = prefs[Keys.IMAGE_MODEL] ?: AiSettings.DEFAULT_IMAGE_MODEL,
            defaultTtsSpeechRate = prefs[Keys.TTS_SPEECH_RATE] ?: 1.08f
        )
    }

    override suspend fun getSettings(): AiSettings = observeSettings().first()

    override suspend fun updateSettings(settings: AiSettings) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.GEMINI_API_KEY] = settings.geminiApiKey.trim()
            prefs[Keys.TEXT_MODEL] = settings.textModel.trim().ifBlank { AiSettings.DEFAULT_TEXT_MODEL }
            prefs[Keys.IMAGE_MODEL] = settings.imageModel.trim().ifBlank { AiSettings.DEFAULT_IMAGE_MODEL }
            prefs[Keys.TTS_SPEECH_RATE] = settings.defaultTtsSpeechRate.coerceIn(0.6f, 1.8f)
        }
    }
}
