package com.samir.aivideostudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.samir.aivideostudio.ui.navigation.StudioRoute
import com.samir.aivideostudio.ui.screens.*
import com.samir.aivideostudio.ui.theme.AiVideoStudioTheme
import com.samir.aivideostudio.ui.theme.StudioColors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AiVideoStudioTheme {
                // Enforce Arabic RTL layout across all 14 screens
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AiVideoStudioRoot()
                }
            }
        }
    }
}

@Composable
fun AiVideoStudioRoot(viewModel: StudioViewModel = viewModel()) {
    val navController = rememberNavController()
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val bottomItems = listOf(
        Triple(StudioRoute.HOME, "الرئيسية", Icons.Default.Home),
        Triple(StudioRoute.AUTO_EDIT, "المونتاج", Icons.Default.AutoAwesome),
        Triple(StudioRoute.MY_PROJECTS, "مشاريعي", Icons.Default.Folder),
        Triple(StudioRoute.EXPORT, "التصدير", Icons.Default.DownloadDone)
    )

    val showBottomBar = currentRoute in bottomItems.map { it.first.route }

    Scaffold(
        containerColor = StudioColors.DeepBlack,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = StudioColors.SurfaceDark) {
                    bottomItems.forEach { (route, label, icon) ->
                        val selected = currentRoute == route.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(route.route) {
                                        popUpTo(StudioRoute.HOME.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = StudioColors.CyanAccent,
                                selectedTextColor = StudioColors.CyanAccent,
                                indicatorColor = StudioColors.PurpleDeep.copy(alpha = 0.5f),
                                unselectedIconColor = StudioColors.TextSecondary,
                                unselectedTextColor = StudioColors.TextSecondary
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            val navigate: (StudioRoute) -> Unit = { route ->
                navController.navigate(route.route) { launchSingleTop = true }
            }
            val goBack: () -> Unit = { navController.popBackStack() }

            NavHost(
                navController = navController,
                startDestination = StudioRoute.HOME.route
            ) {
                composable(StudioRoute.HOME.route) {
                    HomeScreen(state = state, viewModel = viewModel, onNavigate = navigate)
                }
                composable(StudioRoute.NEW_PROJECT.route) {
                    NewProjectScreen(viewModel = viewModel, onNavigate = navigate, onBack = goBack)
                }
                composable(StudioRoute.VIDEO_PICKER.route) {
                    VideoPickerScreen(state = state, viewModel = viewModel, onNavigate = navigate, onBack = goBack)
                }
                composable(StudioRoute.REFERENCE_VIDEO.route) {
                    ReferenceVideoScreen(state = state, viewModel = viewModel, onBack = goBack)
                }
                composable(StudioRoute.AUTO_EDIT.route) {
                    AutoEditScreen(state = state, viewModel = viewModel, onNavigate = navigate, onBack = goBack)
                }
                composable(StudioRoute.TRANSCRIPTION.route) {
                    TranscriptionScreen(state = state, viewModel = viewModel, onNavigate = navigate, onBack = goBack)
                }
                composable(StudioRoute.VOICEOVER.route) {
                    VoiceoverScreen(state = state, viewModel = viewModel, onBack = goBack)
                }
                composable(StudioRoute.CAPTION_EDITOR.route) {
                    CaptionEditorScreen(state = state, viewModel = viewModel, onBack = goBack)
                }
                composable(StudioRoute.EFFECTS.route) {
                    EffectsScreen(state = state, viewModel = viewModel, onBack = goBack)
                }
                composable(StudioRoute.MOTION_GRAPHICS.route) {
                    MotionGraphicsScreen(state = state, viewModel = viewModel, onBack = goBack)
                }
                composable(StudioRoute.PREVIEW.route) {
                    PreviewScreen(state = state, onNavigate = navigate, onBack = goBack)
                }
                composable(StudioRoute.EXPORT.route) {
                    ExportScreen(state = state, viewModel = viewModel, onBack = goBack)
                }
                composable(StudioRoute.MY_PROJECTS.route) {
                    MyProjectsScreen(state = state, viewModel = viewModel, onNavigate = navigate, onBack = goBack)
                }
                composable(StudioRoute.SETTINGS.route) {
                    SettingsScreen(state = state, viewModel = viewModel, onBack = goBack)
                }
            }
        }
    }
}
