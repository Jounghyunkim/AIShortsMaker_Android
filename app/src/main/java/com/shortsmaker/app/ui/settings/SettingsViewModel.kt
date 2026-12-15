package com.shortsmaker.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shortsmaker.app.domain.model.AiSettings
import com.shortsmaker.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val geminiApiKey: String = "",
    val textModel: String = AiSettings.DEFAULT_TEXT_MODEL,
    val imageModel: String = AiSettings.DEFAULT_IMAGE_MODEL,
    val ttsSpeechRate: Float = 1.08f,
    val savedFeedback: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val current = settingsRepository.getSettings()
            _uiState.update {
                it.copy(
                    geminiApiKey = current.geminiApiKey,
                    textModel = current.textModel,
                    imageModel = current.imageModel,
                    ttsSpeechRate = current.defaultTtsSpeechRate
                )
            }
        }
    }

    fun onApiKeyChange(value: String) {
        _uiState.update { it.copy(geminiApiKey = value, savedFeedback = false) }
    }

    fun onTextModelChange(value: String) {
        _uiState.update { it.copy(textModel = value, savedFeedback = false) }
    }

    fun onImageModelChange(value: String) {
        _uiState.update { it.copy(imageModel = value, savedFeedback = false) }
    }

    fun onSpeechRateChange(value: Float) {
        _uiState.update { it.copy(ttsSpeechRate = value, savedFeedback = false) }
    }

    fun save() {
        val state = _uiState.value
        viewModelScope.launch {
            settingsRepository.updateSettings(
                AiSettings(
                    geminiApiKey = state.geminiApiKey,
                    textModel = state.textModel,
                    imageModel = state.imageModel,
                    defaultTtsSpeechRate = state.ttsSpeechRate
                )
            )
            _uiState.update { it.copy(savedFeedback = true) }
        }
    }
}
