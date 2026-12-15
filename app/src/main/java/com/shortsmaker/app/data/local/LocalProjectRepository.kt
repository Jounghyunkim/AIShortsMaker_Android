package com.shortsmaker.app.data.local

import android.content.Context
import com.shortsmaker.app.domain.model.ShortsProject
import com.shortsmaker.app.domain.repository.ProjectRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalProjectRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json
) : ProjectRepository {

    private val projectsDir: File by lazy {
        File(context.filesDir, "projects").apply { mkdirs() }
    }

    private val projectsState = MutableStateFlow<List<ShortsProject>>(loadAllFromDiskSync())

    override fun observeProjects(): Flow<List<ShortsProject>> = projectsState.asStateFlow()

    override suspend fun getProjectById(projectId: String): ShortsProject? = withContext(Dispatchers.IO) {
        projectsState.value.firstOrNull { it.id == projectId } ?: run {
            val file = File(projectsDir, "$projectId.json")
            if (file.exists()) {
                runCatching { json.decodeFromString<ShortsProject>(file.readText()) }.getOrNull()
            } else {
                null
            }
        }
    }

    override suspend fun saveProject(project: ShortsProject) = withContext(Dispatchers.IO) {
        val updated = project.copy(updatedAtEpochMs = System.currentTimeMillis())
        val file = File(projectsDir, "${updated.id}.json")
        file.writeText(json.encodeToString(updated))
        projectsState.value = loadAllFromDiskSync()
    }

    override suspend fun deleteProject(projectId: String) = withContext(Dispatchers.IO) {
        val file = File(projectsDir, "$projectId.json")
        if (file.exists()) {
            file.delete()
        }
        projectsState.value = loadAllFromDiskSync()
    }

    private fun loadAllFromDiskSync(): List<ShortsProject> {
        val files = projectsDir.listFiles { f -> f.extension == "json" } ?: return emptyList()
        return files.mapNotNull { file ->
            runCatching { json.decodeFromString<ShortsProject>(file.readText()) }.getOrNull()
        }.sortedByDescending { it.updatedAtEpochMs }
    }
}
