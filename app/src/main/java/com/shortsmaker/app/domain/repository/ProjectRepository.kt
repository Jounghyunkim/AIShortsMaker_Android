package com.shortsmaker.app.domain.repository

import com.shortsmaker.app.domain.model.ShortsProject
import kotlinx.coroutines.flow.Flow

interface ProjectRepository {
    fun observeProjects(): Flow<List<ShortsProject>>
    suspend fun getProjectById(projectId: String): ShortsProject?
    suspend fun saveProject(project: ShortsProject)
    suspend fun deleteProject(projectId: String)
}
