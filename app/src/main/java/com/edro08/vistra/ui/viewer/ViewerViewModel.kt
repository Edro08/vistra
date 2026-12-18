package com.edro08.vistra.ui.viewer

import com.edro08.vistra.domain.model.CollectionType
import com.edro08.vistra.domain.model.MediaCollection
import com.edro08.vistra.domain.model.MediaItem
import com.edro08.vistra.domain.model.MediaMetadata
import com.edro08.vistra.domain.model.SortOrder
import com.edro08.vistra.domain.model.ViewerMode
import com.edro08.vistra.domain.repository.LibraryRepository
import com.edro08.vistra.domain.repository.SettingsRepository
import com.edro08.vistra.domain.repository.ShareHelper
import com.edro08.vistra.domain.sort.JunkFilter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class ViewerUiState(
    val title: String = "",
    val isCbz: Boolean = false,
    val items: List<MediaItem> = emptyList(),
    val currentIndex: Int = 0,
    val viewerMode: ViewerMode = ViewerMode.PAGER,
    val isRtlReading: Boolean = false,
    val controlsVisible: Boolean = true,
    val isLoading: Boolean = true,
    val detailsMetadata: MediaMetadata? = null,
    val showDetailsSheet: Boolean = false,
    val previousSibling: MediaCollection? = null,
    val nextSibling: MediaCollection? = null,
    val videoLoopDefault: Boolean = false,
    val videoMuteDefault: Boolean = false,
)

class ViewerViewModel(
    private val libraryRepository: LibraryRepository,
    private val settingsRepository: SettingsRepository,
    private val shareHelper: ShareHelper,
    private val targetPath: String,
    private val isCbz: Boolean,
    private val initialIndex: Int? = null,
    private val sortOrder: SortOrder = SortOrder.NAME_ASC,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val pageSaveDebounceMs: Long = 400L,
    private val flushDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _uiState = MutableStateFlow(
        ViewerUiState(
            title = File(targetPath).name.ifBlank { targetPath },
            isCbz = isCbz,
        ),
    )
    val uiState: StateFlow<ViewerUiState> = _uiState.asStateFlow()

    private var savePageJob: Job? = null
    private var pendingSave: Pair<Int, Int>? = null
    private var isSingleLooseFileTarget: Boolean = false

    init {
        loadItems()
    }

    private fun loadItems() {
        scope.launch {
            val settings = settingsRepository.observeSettings().first()
            val defaultMode = settings.defaultViewerMode
            val workPrefs = libraryRepository.getWorkViewerPreferences(targetPath)
            val targetFile = File(targetPath)
            val isSingleLooseFile = !isCbz && targetFile.isFile
            isSingleLooseFileTarget = isSingleLooseFile
            val isSingleVideoTarget = isSingleLooseFile && JunkFilter.isSupportedVideoExtension(targetFile.name)
            var resolvedSingleIndex = 0
            val items: List<MediaItem> = when {
                isCbz -> libraryRepository.getCbzPages(targetPath)
                isSingleLooseFile -> {
                    val parent = targetFile.parentFile
                    val siblings = if (parent != null && parent.isDirectory && parent.canRead()) {
                        libraryRepository.getLooseMedia(parent.absolutePath, sortOrder)
                    } else {
                        emptyList()
                    }
                    val matchIndex = siblings.indexOfFirst { item ->
                        when (item) {
                            is MediaItem.ImageFile -> item.path == targetFile.absolutePath
                            is MediaItem.VideoFile -> item.path == targetFile.absolutePath
                            is MediaItem.CbzPage -> false
                        }
                    }
                    if (siblings.isNotEmpty() && matchIndex >= 0) {
                        resolvedSingleIndex = matchIndex
                        siblings
                    } else {
                        listOf(
                            if (isSingleVideoTarget) {
                                MediaItem.VideoFile(
                                    path = targetFile.absolutePath,
                                    name = targetFile.name,
                                    sizeBytes = targetFile.length(),
                                    lastModified = targetFile.lastModified(),
                                )
                            } else {
                                MediaItem.ImageFile(
                                    path = targetFile.absolutePath,
                                    name = targetFile.name,
                                    sizeBytes = targetFile.length(),
                                    lastModified = targetFile.lastModified(),
                                )
                            },
                        )
                    }
                }
                else -> libraryRepository.getLooseMedia(targetPath, sortOrder)
            }

            val resolvedStart = when {
                items.isEmpty() -> 0
                initialIndex != null -> initialIndex.coerceIn(0, items.lastIndex)
                isSingleLooseFile -> resolvedSingleIndex
                isCbz -> libraryRepository.getCbzLastPage(targetPath).coerceIn(0, items.lastIndex)
                else -> 0
            }

            val (previousSibling, nextSibling) = if (isSingleLooseFile) {
                null to null
            } else {
                resolveSiblingNavigation()
            }

            val initialMode = if (isSingleVideoTarget) {
                ViewerMode.PAGER
            } else {
                workPrefs?.viewerMode ?: defaultMode
            }

            _uiState.update {
                it.copy(
                    items = items,
                    currentIndex = resolvedStart,
                    viewerMode = initialMode,
                    isRtlReading = workPrefs?.isRtl ?: false,
                    isLoading = false,
                    previousSibling = previousSibling,
                    nextSibling = nextSibling,
                    videoLoopDefault = settings.videoLoopDefault,
                    videoMuteDefault = settings.videoMuteDefault,
                )
            }

            if (items.isNotEmpty() && !isSingleLooseFile) {
                libraryRepository.saveCbzLastPage(targetPath, resolvedStart, items.size)
            }
        }
    }

    private suspend fun resolveSiblingNavigation(): Pair<MediaCollection?, MediaCollection?> {
        val currentCollection = libraryRepository.observeCollection(targetPath).first()
            ?: return null to null
        val parentPath = currentCollection.parentPath
        if (parentPath.isBlank()) return null to null

        val siblings = libraryRepository.observeChildCollections(parentPath, sortOrder).first()
            .filter { col ->
                col.path == targetPath ||
                    (col.type == CollectionType.CBZ && col.itemCount > 0) ||
                    (col.type == CollectionType.FOLDER && col.directImageCount > 0)
            }
        val currentIdx = siblings.indexOfFirst { it.path == targetPath }
        if (currentIdx == -1) return null to null

        return siblings.getOrNull(currentIdx - 1) to siblings.getOrNull(currentIdx + 1)
    }

    fun onPageChanged(newIndex: Int) {
        val current = _uiState.value
        if (current.items.isEmpty()) return
        val clamped = newIndex.coerceIn(0, current.items.lastIndex)
        if (clamped == current.currentIndex) return

        _uiState.update { it.copy(currentIndex = clamped) }
        if (isSingleLooseFileTarget) return
        val totalPages = current.items.size
        pendingSave = clamped to totalPages
        savePageJob?.cancel()
        savePageJob = scope.launch {
            if (pageSaveDebounceMs > 0L) {
                delay(pageSaveDebounceMs)
            }
            pendingSave = null
            libraryRepository.saveCbzLastPage(targetPath, clamped, totalPages)
        }
    }

    fun toggleControls() {
        _uiState.update { it.copy(controlsVisible = !it.controlsVisible) }
    }

    fun setControlsVisible(visible: Boolean) {
        _uiState.update { if (it.controlsVisible == visible) it else it.copy(controlsVisible = visible) }
    }

    fun setViewerMode(mode: ViewerMode) {
        _uiState.update { it.copy(viewerMode = mode) }
        val rtl = _uiState.value.isRtlReading
        scope.launch {
            libraryRepository.saveWorkViewerPreferences(targetPath, mode, rtl)
        }
    }

    /**
     * Cascade Mode (Option B): tapping a static video card switches straight to
     * Pager mode at that exact video's index.
     */
    fun openVideoInPager(index: Int) {
        val current = _uiState.value
        if (current.items.isEmpty()) return
        val clamped = index.coerceIn(0, current.items.lastIndex)
        _uiState.update {
            it.copy(
                currentIndex = clamped,
                viewerMode = ViewerMode.PAGER,
            )
        }
        val rtl = _uiState.value.isRtlReading
        scope.launch {
            libraryRepository.saveWorkViewerPreferences(targetPath, ViewerMode.PAGER, rtl)
        }
    }

    fun toggleRtlReading() {
        val nextRtl = !_uiState.value.isRtlReading
        val mode = _uiState.value.viewerMode
        _uiState.update { it.copy(isRtlReading = nextRtl) }
        scope.launch {
            libraryRepository.saveWorkViewerPreferences(targetPath, mode, nextRtl)
        }
    }

    fun openDetails() {
        val state = _uiState.value
        val item = state.items.getOrNull(state.currentIndex) ?: return
        _uiState.update { it.copy(showDetailsSheet = true, detailsMetadata = null) }
        scope.launch {
            val meta = libraryRepository.readImageMetadata(
                item = item,
                totalPages = if (isCbz) state.items.size else null,
            )
            _uiState.update { it.copy(detailsMetadata = meta) }
        }
    }

    fun closeDetails() {
        _uiState.update { it.copy(showDetailsSheet = false) }
    }

    fun shareCurrentImage() {
        val state = _uiState.value
        val item = state.items.getOrNull(state.currentIndex) ?: return
        scope.launch(Dispatchers.IO) {
            when (item) {
                is MediaItem.ImageFile -> shareHelper.shareLooseMedia(item.path)
                is MediaItem.VideoFile -> shareHelper.shareLooseMedia(item.path)
                is MediaItem.CbzPage -> shareHelper.shareCbzPage(item.cbzPath, item.entryName)
            }
        }
    }

    fun adjacentPrefetchIndices(currentIndex: Int, itemCount: Int): List<Int> {
        if (itemCount <= 0) return emptyList()
        val idx = currentIndex.coerceIn(0, itemCount - 1)
        return listOf(idx - 1, idx + 1, idx + 2)
            .filter { it in 0 until itemCount && it != idx }
    }

    fun dispose() {
        savePageJob?.cancel()
        val toFlush = pendingSave
        pendingSave = null
        if (toFlush != null) {
            CoroutineScope(SupervisorJob() + flushDispatcher).launch {
                libraryRepository.saveCbzLastPage(targetPath, toFlush.first, toFlush.second)
            }
        }
        scope.cancel()
    }
}
