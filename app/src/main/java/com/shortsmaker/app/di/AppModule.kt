package com.shortsmaker.app.di

import com.shortsmaker.app.data.ai.GeminiAiDirectorRepository
import com.shortsmaker.app.data.local.DataStoreSettingsRepository
import com.shortsmaker.app.data.local.LocalProjectRepository
import com.shortsmaker.app.data.tts.AndroidTtsEngine
import com.shortsmaker.app.domain.repository.AiDirectorRepository
import com.shortsmaker.app.domain.repository.ProjectRepository
import com.shortsmaker.app.domain.repository.SettingsRepository
import com.shortsmaker.app.domain.repository.TtsEngine
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkAndSerializationModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
        isLenient = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryBindingsModule {

    @Binds
    @Singleton
    abstract fun bindAiDirectorRepository(
        impl: GeminiAiDirectorRepository
    ): AiDirectorRepository

    @Binds
    @Singleton
    abstract fun bindProjectRepository(
        impl: LocalProjectRepository
    ): ProjectRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(
        impl: DataStoreSettingsRepository
    ): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindTtsEngine(
        impl: AndroidTtsEngine
    ): TtsEngine
}
