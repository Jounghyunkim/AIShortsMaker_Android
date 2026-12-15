package com.shortsmaker.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.shortsmaker.app.ui.editor.ShortsEditorScreen
import com.shortsmaker.app.ui.input.InputStudioScreen
import com.shortsmaker.app.ui.settings.SettingsScreen

private object Routes {
    const val INPUT = "input"
    const val EDITOR = "editor/{projectId}"
    const val SETTINGS = "settings"

    fun editor(projectId: String) = "editor/$projectId"
}

@Composable
fun ShortsNavGraph() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.INPUT
    ) {
        composable(Routes.INPUT) {
            InputStudioScreen(
                onOpenProject = { projectId ->
                    navController.navigate(Routes.editor(projectId))
                },
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS)
                }
            )
        }

        composable(
            route = Routes.EDITOR,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType })
        ) {
            ShortsEditorScreen(
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
