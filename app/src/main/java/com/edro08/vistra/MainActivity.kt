package com.edro08.vistra

import android.content.Intent
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.edro08.vistra.domain.model.CollectionType
import com.edro08.vistra.domain.model.SortOrder
import com.edro08.vistra.ui.explorer.ExplorerScreen
import com.edro08.vistra.ui.explorer.ExplorerViewModel
import com.edro08.vistra.ui.library.LibraryScreen
import com.edro08.vistra.ui.library.LibraryViewModel
import com.edro08.vistra.ui.settings.SettingsScreen
import com.edro08.vistra.ui.settings.SettingsViewModel
import com.edro08.vistra.ui.theme.VistraTheme
import com.edro08.vistra.ui.viewer.ViewerScreen
import com.edro08.vistra.ui.viewer.ViewerViewModel

private sealed interface VistraRoute {
    data object Library : VistraRoute
    data class Explorer(
        val rootPath: String,
        val currentPath: String,
        val isCbz: Boolean,
    ) : VistraRoute

    data class Viewer(
        val targetPath: String,
        val isCbz: Boolean,
        val startIndex: Int?,
        val sortOrder: SortOrder,
    ) : VistraRoute

    data object SettingsRoute : VistraRoute
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
        )

        val container = (application as VistraApplication).container

        setContent {
            VistraTheme {
                VistraApp(
                    container = container,
                    onRequestAllFilesPermission = { openAllFilesAccessSettings() },
                )
            }
        }
    }

    private fun openAllFilesAccessSettings() {
        val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
            data = "package:$packageName".toUri()
        }
        runCatching { startActivity(intent) }.onFailure {
            startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    }
}

@Composable
private fun VistraApp(
    container: com.edro08.vistra.di.AppContainer,
    onRequestAllFilesPermission: () -> Unit,
) {
    val backStack = remember { mutableStateListOf<VistraRoute>(VistraRoute.Library) }
    val currentRoute = backStack.last()

    val libraryViewModel = remember {
        LibraryViewModel(
            libraryRepository = container.libraryRepository,
            initialPermissionGranted = Environment.isExternalStorageManager(),
            settingsRepository = container.settingsRepository,
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                libraryViewModel.onPermissionStatusChanged(Environment.isExternalStorageManager())
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            libraryViewModel.dispose()
        }
    }

    BackHandler(enabled = backStack.size > 1) {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    when (currentRoute) {
        is VistraRoute.Library -> {
            LibraryScreen(
                viewModel = libraryViewModel,
                onRequestAllFilesPermission = onRequestAllFilesPermission,
                onOpenSettings = { backStack.add(VistraRoute.SettingsRoute) },
                onOpenFolder = { col ->
                    backStack.add(
                        VistraRoute.Explorer(
                            rootPath = col.rootPath,
                            currentPath = col.path,
                            isCbz = false,
                        ),
                    )
                },
                onOpenCbz = { col ->
                    // Opening a .cbz directly from Library resumes its last-viewed page silently (AC-08)
                    backStack.add(
                        VistraRoute.Viewer(
                            targetPath = col.path,
                            isCbz = true,
                            startIndex = null,
                            sortOrder = SortOrder.NAME_ASC,
                        ),
                    )
                },
                onOpenRootImage = { rootCol, index ->
                    backStack.add(
                        VistraRoute.Viewer(
                            targetPath = rootCol.path,
                            isCbz = false,
                            startIndex = index,
                            sortOrder = libraryViewModel.uiState.value.sortOrder,
                        ),
                    )
                },
            )
        }

        is VistraRoute.Explorer -> {
            val explorerViewModel = remember(currentRoute.currentPath, currentRoute.isCbz) {
                ExplorerViewModel(
                    libraryRepository = container.libraryRepository,
                    rootPath = currentRoute.rootPath,
                    currentPath = currentRoute.currentPath,
                    isCbz = currentRoute.isCbz,
                )
            }
            DisposableEffect(explorerViewModel) {
                onDispose { explorerViewModel.dispose() }
            }

            ExplorerScreen(
                viewModel = explorerViewModel,
                onBack = {
                    if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                },
                onOpenSettings = { backStack.add(VistraRoute.SettingsRoute) },
                onOpenSubCollection = { col ->
                    backStack.add(
                        VistraRoute.Explorer(
                            rootPath = col.rootPath,
                            currentPath = col.path,
                            isCbz = col.type == CollectionType.CBZ,
                        ),
                    )
                },
                onOpenViewer = { path, startIdx, isCbz, sortOrder ->
                    backStack.add(
                        VistraRoute.Viewer(
                            targetPath = path,
                            isCbz = isCbz,
                            startIndex = startIdx,
                            sortOrder = sortOrder,
                        ),
                    )
                },
            )
        }

        is VistraRoute.Viewer -> {
            val viewerViewModel = remember(
                currentRoute.targetPath,
                currentRoute.isCbz,
                currentRoute.startIndex,
            ) {
                ViewerViewModel(
                    libraryRepository = container.libraryRepository,
                    settingsRepository = container.settingsRepository,
                    shareHelper = container.shareHelper,
                    targetPath = currentRoute.targetPath,
                    isCbz = currentRoute.isCbz,
                    initialIndex = currentRoute.startIndex,
                    sortOrder = currentRoute.sortOrder,
                )
            }
            DisposableEffect(viewerViewModel) {
                onDispose { viewerViewModel.dispose() }
            }

            ViewerScreen(
                viewModel = viewerViewModel,
                onBack = {
                    if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                },
            )
        }

        is VistraRoute.SettingsRoute -> {
            val settingsViewModel = remember {
                SettingsViewModel(
                    libraryRepository = container.libraryRepository,
                    settingsRepository = container.settingsRepository,
                )
            }
            DisposableEffect(settingsViewModel) {
                onDispose { settingsViewModel.dispose() }
            }

            SettingsScreen(
                viewModel = settingsViewModel,
                onBack = {
                    if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                },
            )
        }
    }
}
