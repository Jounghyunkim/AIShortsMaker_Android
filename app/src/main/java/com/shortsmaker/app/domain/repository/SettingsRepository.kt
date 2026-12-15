package com.shortsmaker.app.domain.repository

import com.shortsmaker.app.domain.model.AiSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observeSettings(): Flow<AiSettings>
    suspend fun getSettings(): AiSettings
    suspend fun updateSettings(settings: AiSettings)
}
