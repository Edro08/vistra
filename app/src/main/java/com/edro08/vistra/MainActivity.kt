package com.edro08.vistra

import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.edro08.vistra.domain.model.CollectionType
import com.edro08.vistra.domain.model.SortOrder
import com.edro08.vistra.domain.sort.JunkFilter
import com.edro08.vistra.ui.components.LocalVideoMetadataProvider
import com.edro08.vistra.ui.explorer.ExplorerScreen
import com.edro08.vistra.ui.explorer.ExplorerViewModel
import com.edro08.vistra.ui.library.LibraryScreen
import com.edro08.vistra.ui.library.LibraryViewModel
import com.edro08.vistra.ui.settings.SettingsScreen
import com.edro08.vistra.ui.settings.SettingsViewModel
import com.edro08.vistra.ui.theme.VistraColors
import com.edro08.vistra.ui.theme.VistraTheme
import com.edro08.vistra.ui.viewer.ViewerScreen
import com.edro08.vistra.ui.viewer.ViewerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File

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

    private var pendingExternalUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
        )

        val container = (application as VistraApplication).container
        val initialSettings = runBlocking {
            container.settingsRepository.observeSettings().first()
        }
        val lockInitially = initialSettings.biometricLockEnabled
        if (intent?.action == Intent.ACTION_VIEW) {
            pendingExternalUri = intent.data
        }

        setContent {
            val appSettings by container.settingsRepository.observeSettings()
                .collectAsState(initial = initialSettings)
            VistraTheme(gradientTheme = appSettings.gradientTheme) {
                CompositionLocalProvider(
                    LocalVideoMetadataProvider provides container.videoMetadataProvider,
                ) {
                    var isUnlocked by remember { mutableStateOf(!lockInitially) }
                    var authError by remember { mutableStateOf<String?>(null) }
                    if (!isUnlocked) {
                        LaunchedEffect(Unit) {
                            promptBiometricUnlock(
                                onSuccess = {
                                    authError = null
                                    isUnlocked = true
                                },
                                onError = { msg -> authError = msg },
                            )
                        }
                        BiometricLockGate(
                            errorMessage = authError,
                            onUnlockClick = {
                                authError = null
                                promptBiometricUnlock(
                                    onSuccess = {
                                        authError = null
                                        isUnlocked = true
                                    },
                                    onError = { msg -> authError = msg },
                                )
                            },
                        )
                    } else {
                        VistraApp(
                            container = container,
                            externalViewUri = pendingExternalUri,
                            onConsumeExternalUri = { pendingExternalUri = null },
                            resolveExternalUri = { uri -> stageOrResolveExternalUri(uri) },
                            onRequestAllFilesPermission = { openAllFilesAccessSettings() },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_VIEW && intent.data != null) {
            pendingExternalUri = intent.data
        }
    }

    private fun promptBiometricUnlock(
        onSuccess: () -> Unit,
        onError: (String?) -> Unit,
    ) {
        val manager = getSystemService(BiometricManager::class.java)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (manager == null || manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            onSuccess()
            return
        }
        runCatching {
            val prompt = BiometricPrompt.Builder(this)
                .setTitle("Vistra")
                .setSubtitle("Desbloquea para ver tu biblioteca")
                .setAllowedAuthenticators(authenticators)
                .build()
            prompt.authenticate(
                CancellationSignal(),
                mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                        ) {
                            onError(errString?.toString())
                        }
                    }
                },
            )
        }.onFailure { err ->
            onError(err.localizedMessage ?: "No se pudo iniciar la autenticación")
        }
    }

    private suspend fun stageOrResolveExternalUri(uri: Uri): Pair<String, Boolean>? =
        withContext(Dispatchers.IO) {
            if (uri.scheme == "file") {
                val path = uri.path ?: return@withContext null
                val isCbz = path.endsWith(".cbz", ignoreCase = true)
                return@withContext path to isCbz
            }
            val rawName = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                ?.replace(Regex("[^A-Za-z0-9._-]"), "_")
                ?: "external_media"
            val mime = contentResolver.getType(uri).orEmpty().lowercase()
            val isCbz = rawName.endsWith(".cbz", ignoreCase = true) ||
                mime.contains("comicbook") ||
                mime.contains("cbz")
            val displayName = ensureMediaExtension(rawName, mime, isCbz)
            val dir = File(cacheDir, "external_view").apply {
                mkdirs()
                listFiles()?.forEach { runCatching { it.delete() } }
            }
            val outFile = File(dir, displayName)
            contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext null
            outFile.absolutePath to isCbz
        }

    private fun ensureMediaExtension(rawName: String, mime: String, isCbz: Boolean): String {
        if (isCbz) {
            return if (rawName.endsWith(".cbz", ignoreCase = true)) rawName else "$rawName.cbz"
        }
        if (JunkFilter.isSupportedImageExtension(rawName) || JunkFilter.isSupportedVideoExtension(rawName)) {
            return rawName
        }
        val inferred = when {
            mime == "video/mp4" -> ".mp4"
            mime == "video/webm" -> ".webm"
            mime == "video/quicktime" -> ".mov"
            mime == "video/x-matroska" -> ".mkv"
            mime.startsWith("video/") -> ".mp4"
            mime == "image/png" -> ".png"
            mime == "image/webp" -> ".webp"
            mime == "image/gif" -> ".gif"
            mime == "image/avif" -> ".avif"
            mime.startsWith("image/") -> ".jpg"
            else -> ""
        }
        return rawName + inferred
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
private fun BiometricLockGate(
    errorMessage: String?,
    onUnlockClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VistraColors.CanvasBlack)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = VistraColors.AccentPrimary,
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Vistra bloqueada",
            style = MaterialTheme.typography.headlineSmall,
        )
        if (!errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = VistraColors.TextSecondary,
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onUnlockClick,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = VistraColors.AccentPrimary,
                contentColor = VistraColors.TextOnAccent,
            ),
        ) {
            Text("Desbloquear")
        }
    }
}

@Composable
private fun VistraApp(
    container: com.edro08.vistra.di.AppContainer,
    externalViewUri: Uri?,
    onConsumeExternalUri: () -> Unit,
    resolveExternalUri: suspend (Uri) -> Pair<String, Boolean>?,
    onRequestAllFilesPermission: () -> Unit,
) {
    val backStack = remember { mutableStateListOf<VistraRoute>(VistraRoute.Library) }
    val currentRoute = backStack.last()
    val libraryListState = rememberLazyListState()
    val explorerCache = remember { mutableMapOf<String, Pair<ExplorerViewModel, LazyGridState>>() }

    fun explorerKey(route: VistraRoute.Explorer): String = "${route.currentPath}::${route.isCbz}"

    fun popBackStack() {
        if (backStack.size <= 1) return
        val popped = backStack.removeAt(backStack.lastIndex)
        if (popped is VistraRoute.Explorer) {
            val key = explorerKey(popped)
            val stillInStack = backStack.any { it is VistraRoute.Explorer && explorerKey(it) == key }
            if (!stillInStack) {
                explorerCache.remove(key)?.first?.dispose()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            explorerCache.values.forEach { it.first.dispose() }
            explorerCache.clear()
        }
    }

    LaunchedEffect(externalViewUri) {
        val uri = externalViewUri ?: return@LaunchedEffect
        val resolved = resolveExternalUri(uri)
        onConsumeExternalUri()
        if (resolved != null) {
            backStack.add(
                VistraRoute.Viewer(
                    targetPath = resolved.first,
                    isCbz = resolved.second,
                    startIndex = null,
                    sortOrder = SortOrder.NAME_ASC,
                ),
            )
        }
    }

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
        popBackStack()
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
                onOpenRecent = { recent ->
                    backStack.add(
                        VistraRoute.Viewer(
                            targetPath = recent.collection.path,
                            isCbz = recent.collection.type == CollectionType.CBZ,
                            startIndex = recent.lastPageIndex,
                            sortOrder = libraryViewModel.uiState.value.sortOrder,
                        ),
                    )
                },
                listState = libraryListState,
            )
        }

        is VistraRoute.Explorer -> {
            val key = explorerKey(currentRoute)
            key(key) {
                val (explorerViewModel, gridState) = remember(key) {
                    explorerCache.getOrPut(key) {
                        ExplorerViewModel(
                            libraryRepository = container.libraryRepository,
                            rootPath = currentRoute.rootPath,
                            currentPath = currentRoute.currentPath,
                            isCbz = currentRoute.isCbz,
                            settingsRepository = container.settingsRepository,
                        ) to LazyGridState()
                    }
                }
                LaunchedEffect(currentRoute) {
                    explorerViewModel.refreshResumeMarker()
                }

                ExplorerScreen(
                    viewModel = explorerViewModel,
                    gridState = gridState,
                    onBack = { popBackStack() },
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
        }

        is VistraRoute.Viewer -> {
            key(currentRoute.targetPath, currentRoute.isCbz, currentRoute.startIndex) {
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
                    onBack = { popBackStack() },
                    onOpenSibling = { sibling ->
                        backStack[backStack.lastIndex] = VistraRoute.Viewer(
                            targetPath = sibling.path,
                            isCbz = sibling.type == CollectionType.CBZ,
                            startIndex = null,
                            sortOrder = currentRoute.sortOrder,
                        )
                    },
                )
            }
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
                onBack = { popBackStack() },
            )
        }
    }
}
