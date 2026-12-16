package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.glyphwilds.CodexScreen
import com.example.ui.glyphwilds.GlyphWildsPlayScreen
import com.example.ui.glyphwilds.HallOfLegendsScreen
import com.example.ui.glyphwilds.WorldForgeScreen
import com.example.ui.hub.HubScreen
import com.example.ui.meridian.MeridianScreen
import com.example.ui.theme.GlyphWildsTheme
import com.example.ui.voidloop.VoidloopScreen
import com.example.viewmodel.GlyphWildsViewModel
import com.example.viewmodel.MeridianViewModel
import com.example.viewmodel.VoidloopViewModel

object Routes {
    const val HUB = "hub"
    const val WORLD_FORGE = "world_forge"
    const val PLAY = "play"
    const val LEGENDS = "legends"
    const val CODEX = "codex"
    const val VOIDLOOP = "voidloop"
    const val MERIDIAN = "meridian"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GlyphWildsTheme {
                GlyphWildsAppNav()
            }
        }
    }
}

@Composable
fun GlyphWildsAppNav() {
    val navController = rememberNavController()
    val glyphViewModel: GlyphWildsViewModel = viewModel()
    val voidloopViewModel: VoidloopViewModel = viewModel()
    val meridianViewModel: MeridianViewModel = viewModel()

    NavHost(navController = navController, startDestination = Routes.HUB) {
        composable(Routes.HUB) {
            HubScreen(
                viewModel = glyphViewModel,
                onNewWorld = { navController.navigate(Routes.WORLD_FORGE) },
                onResumeWorld = { worldId ->
                    glyphViewModel.loadSavedWorld(worldId) {
                        navController.navigate(Routes.PLAY)
                    }
                },
                onOpenLegends = { navController.navigate(Routes.LEGENDS) },
                onOpenCodex = { navController.navigate(Routes.CODEX) },
                onOpenVoidloop = { navController.navigate(Routes.VOIDLOOP) },
                onOpenMeridian = { navController.navigate(Routes.MERIDIAN) }
            )
        }
        composable(Routes.WORLD_FORGE) {
            WorldForgeScreen(
                onBack = { navController.popBackStack() },
                onCreateWorld = { config, drafts ->
                    glyphViewModel.startNewWorld(config, drafts) {
                        navController.navigate(Routes.PLAY) {
                            popUpTo(Routes.HUB)
                        }
                    }
                }
            )
        }
        composable(Routes.PLAY) {
            GlyphWildsPlayScreen(
                viewModel = glyphViewModel,
                onExitToHub = {
                    navController.popBackStack(Routes.HUB, inclusive = false)
                },
                onOpenLegends = {
                    navController.navigate(Routes.LEGENDS) {
                        popUpTo(Routes.HUB)
                    }
                }
            )
        }
        composable(Routes.LEGENDS) {
            HallOfLegendsScreen(
                viewModel = glyphViewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.CODEX) {
            CodexScreen(
                viewModel = glyphViewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.VOIDLOOP) {
            VoidloopScreen(
                viewModel = voidloopViewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.MERIDIAN) {
            MeridianScreen(
                viewModel = meridianViewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
