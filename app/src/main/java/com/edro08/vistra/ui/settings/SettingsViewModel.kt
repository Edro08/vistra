package com.edro08.vistra.ui.settings

import com.edro08.vistra.domain.model.AppSettings
import com.edro08.vistra.domain.model.ExplorationMode
import com.edro08.vistra.domain.model.RootFolder
import com.edro08.vistra.domain.model.ViewerMode
import com.edro08.vistra.domain.repository.LibraryRepository
import com.edro08.vistra.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val rootFolders: List<RootFolder> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val cacheUsageBytes: Long = 0L,
    val cacheClearedBanner: Boolean = false,
    val isScanning: Boolean = false,
)

class SettingsViewModel(
    private val libraryRepository: LibraryRepository,
    private val settingsRepository: SettingsRepository,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val cacheUsageBytes = MutableStateFlow(0L)
    private val cacheClearedBanner = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        libraryRepository.observeRootFolders(),
        settingsRepository.observeSettings(),
        cacheUsageBytes,
        cacheClearedBanner,
        libraryRepository.observeScanningState(),
    ) { roots, settings, usage, cleared, scanning ->
        SettingsUiState(
            rootFolders = roots,
            settings = settings,
            cacheUsageBytes = usage,
            cacheClearedBanner = cleared,
            isScanning = scanning,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = SettingsUiState(),
    )

    init {
        refreshCacheUsage()
    }

    fun refreshCacheUsage() {
        scope.launch {
            cacheUsageBytes.value = settingsRepository.getCacheUsageBytes()
        }
    }

    fun addRootFolder(path: String) {
        scope.launch {
            libraryRepository.addRootFolder(path)
        }
    }

    fun removeRootFolder(path: String) {
        scope.launch {
            libraryRepository.removeRootFolder(path)
        }
    }

    fun setDefaultExplorationMode(mode: ExplorationMode) {
        scope.launch {
            settingsRepository.setDefaultExplorationMode(mode)
        }
    }

    fun setDefaultViewerMode(mode: ViewerMode) {
        scope.launch {
            settingsRepository.setDefaultViewerMode(mode)
        }
    }

    fun setCacheCapBytes(capBytes: Long) {
        scope.launch {
            settingsRepository.setCacheCapBytes(capBytes)
        }
    }

    fun setShowHiddenFiles(show: Boolean) {
        scope.launch {
            settingsRepository.setShowHiddenFiles(show)
            libraryRepository.refreshAll(forceFullScan = true)
        }
    }

    fun clearCache() {
        scope.launch {
            settingsRepository.clearImageCache()
            cacheUsageBytes.value = settingsRepository.getCacheUsageBytes()
            cacheClearedBanner.value = true
        }
    }

    fun dismissCacheClearedBanner() {
        cacheClearedBanner.value = false
    }

    fun reindexAll() {
        scope.launch {
            libraryRepository.refreshAll(forceFullScan = true)
        }
    }

    fun dispose() {
        scope.cancel()
    }
}
