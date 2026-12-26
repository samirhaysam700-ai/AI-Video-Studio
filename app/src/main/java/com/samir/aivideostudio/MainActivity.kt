package com.samir.aivideostudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MovieCreation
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
        Triple(StudioRoute.EDITOR, "الاستوديو", Icons.Default.MovieCreation),
        Triple(StudioRoute.MY_PROJECTS, "مشاريعي", Icons.Default.Folder),
        Triple(StudioRoute.EXPORT, "التصدير", Icons.Default.DownloadDone)
    )

    // Hide main bottom bar inside the full-screen CapCut Editor so the CapCut tool dock owns the bottom edge
    val showBottomBar = currentRoute in listOf(
        StudioRoute.HOME.route,
        StudioRoute.MY_PROJECTS.route,
        StudioRoute.EXPORT.route
    )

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
                composable(StudioRoute.EDITOR.route) {
                    CapCutEditorScreen(state = state, viewModel = viewModel, onNavigate = navigate, onBack = goBack)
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
                    CapCutEditorScreen(state = state, viewModel = viewModel, initialTool = CapCutToolTab.EDIT, onNavigate = navigate, onBack = goBack)
                }
                composable(StudioRoute.TRANSCRIPTION.route) {
                    CapCutEditorScreen(state = state, viewModel = viewModel, initialTool = CapCutToolTab.CAPTIONS, onNavigate = navigate, onBack = goBack)
                }
                composable(StudioRoute.VOICEOVER.route) {
                    CapCutEditorScreen(state = state, viewModel = viewModel, initialTool = CapCutToolTab.AUDIO, onNavigate = navigate, onBack = goBack)
                }
                composable(StudioRoute.CAPTION_EDITOR.route) {
                    CapCutEditorScreen(state = state, viewModel = viewModel, initialTool = CapCutToolTab.CAPTIONS, onNavigate = navigate, onBack = goBack)
                }
                composable(StudioRoute.EFFECTS.route) {
                    CapCutEditorScreen(state = state, viewModel = viewModel, initialTool = CapCutToolTab.FILTERS, onNavigate = navigate, onBack = goBack)
                }
                composable(StudioRoute.MOTION_GRAPHICS.route) {
                    CapCutEditorScreen(state = state, viewModel = viewModel, initialTool = CapCutToolTab.MOTION, onNavigate = navigate, onBack = goBack)
                }
                composable(StudioRoute.PREVIEW.route) {
                    CapCutEditorScreen(state = state, viewModel = viewModel, initialTool = CapCutToolTab.NONE, onNavigate = navigate, onBack = goBack)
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
