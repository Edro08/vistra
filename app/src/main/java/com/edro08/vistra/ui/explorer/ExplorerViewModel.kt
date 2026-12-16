package com.edro08.vistra.ui.explorer

import com.edro08.vistra.domain.model.CollectionType
import com.edro08.vistra.domain.model.ExplorationMode
import com.edro08.vistra.domain.model.MediaCollection
import com.edro08.vistra.domain.model.MediaItem
import com.edro08.vistra.domain.model.SortOrder
import com.edro08.vistra.domain.repository.LibraryRepository
import com.edro08.vistra.domain.repository.SettingsRepository
import com.edro08.vistra.domain.sort.NaturalSortComparator
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class ExplorerUiState(
    val rootPath: String = "",
    val currentPath: String = "",
    val title: String = "",
    val isCbz: Boolean = false,
    val explorationMode: ExplorationMode = ExplorationMode.STRUCTURED,
    val sortOrder: SortOrder = SortOrder.NAME_ASC,
    val childCollections: List<MediaCollection> = emptyList(),
    val flattenedCollections: List<MediaCollection> = emptyList(),
    val looseMedia: List<MediaItem> = emptyList(),
    val cbzPages: List<MediaItem.CbzPage> = emptyList(),
    val cbzResumePageIndex: Int? = null,
    val isScanning: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ExplorerViewModel(
    private val libraryRepository: LibraryRepository,
    val rootPath: String,
    val currentPath: String,
    val isCbz: Boolean,
    private val settingsRepository: SettingsRepository? = null,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    computationDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private val sortOrder = MutableStateFlow(SortOrder.NAME_ASC)
    private val explorationMode = MutableStateFlow(ExplorationMode.STRUCTURED)
    private val looseMedia = MutableStateFlow<List<MediaItem>>(emptyList())
    private val cbzPages = MutableStateFlow<List<MediaItem.CbzPage>>(emptyList())
    private val cbzResumePage = MutableStateFlow<Int?>(null)

    private val childCollectionsFlow = combine(explorationMode, sortOrder) { mode, order ->
        mode to order
    }.flatMapLatest { (mode, order) ->
        if (isCbz || mode != ExplorationMode.STRUCTURED) flow { emit(emptyList()) }
        else libraryRepository.observeChildCollections(currentPath, order)
    }

    private val flattenedCollectionsFlow = combine(explorationMode, sortOrder) { mode, order ->
        mode to order
    }.flatMapLatest { (mode, order) ->
        if (isCbz || mode != ExplorationMode.FLATTENED_COVERS) flow { emit(emptyList()) }
        else libraryRepository.observeFlattenedCollections(rootPath, order)
    }

    val uiState: StateFlow<ExplorerUiState> = combine(
        explorationMode,
        sortOrder,
        childCollectionsFlow,
        flattenedCollectionsFlow,
        looseMedia,
        cbzPages,
        cbzResumePage,
        libraryRepository.observeScanningState(),
    ) { values ->
        val mode = values[0] as ExplorationMode
        val order = values[1] as SortOrder
        @Suppress("UNCHECKED_CAST")
        val children = values[2] as List<MediaCollection>
        @Suppress("UNCHECKED_CAST")
        val flattened = values[3] as List<MediaCollection>
        @Suppress("UNCHECKED_CAST")
        val loose = values[4] as List<MediaItem>
        @Suppress("UNCHECKED_CAST")
        val pages = values[5] as List<MediaItem.CbzPage>
        val resume = values[6] as Int?
        val scanning = values[7] as Boolean

        val title = File(currentPath).name.ifBlank { currentPath }
        ExplorerUiState(
            rootPath = rootPath,
            currentPath = currentPath,
            title = title,
            isCbz = isCbz,
            explorationMode = mode,
            sortOrder = order,
            childCollections = children,
            flattenedCollections = flattened.map { col ->
                if (col.type == CollectionType.FOLDER) {
                    col.copy(itemCount = col.directImageCount)
                } else {
                    col
                }
            },
            looseMedia = loose,
            cbzPages = pages,
            cbzResumePageIndex = resume,
            isScanning = scanning,
        )
    }.flowOn(computationDispatcher)
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ExplorerUiState(
                rootPath = rootPath,
                currentPath = currentPath,
                title = File(currentPath).name.ifBlank { currentPath },
                isCbz = isCbz,
            ),
        )

    init {
        loadInitialData()
        observeMediaVisibilitySettings()
    }

    private fun observeMediaVisibilitySettings() {
        if (isCbz || settingsRepository == null) return
        scope.launch {
            settingsRepository.observeSettings()
                .map { it.showVideos to it.showHiddenFiles }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    looseMedia.value = libraryRepository.getLooseMedia(currentPath, sortOrder.value)
                }
        }
    }

    private fun loadInitialData() {
        scope.launch {
            if (isCbz) {
                val pages = libraryRepository.getCbzPages(currentPath)
                val last = libraryRepository.getCbzLastPage(currentPath)
                cbzPages.value = pages
                cbzResumePage.value = if (last > 0 && last < pages.size) last else null
            } else {
                val savedMode = libraryRepository.getRootExplorationMode(rootPath)
                if (savedMode != null) {
                    explorationMode.value = savedMode
                }
                looseMedia.value = libraryRepository.getLooseMedia(currentPath, sortOrder.value)
            }
        }
    }

    fun refreshResumeMarker() {
        if (!isCbz) return
        scope.launch {
            val pages = cbzPages.value
            val last = libraryRepository.getCbzLastPage(currentPath)
            cbzResumePage.value = if (last > 0 && last < pages.size) last else null
        }
    }

    fun setExplorationMode(mode: ExplorationMode) {
        if (explorationMode.value == mode) return
        explorationMode.value = mode
        scope.launch {
            libraryRepository.setRootExplorationMode(rootPath, mode)
        }
    }

    fun setSortOrder(order: SortOrder) {
        if (sortOrder.value == order) return
        sortOrder.value = order
        if (!isCbz) {
            val current = looseMedia.value
            if (current.isNotEmpty()) {
                looseMedia.value = sortLooseMedia(current, order)
            }
        }
    }

    private fun sortLooseMedia(
        list: List<MediaItem>,
        order: SortOrder,
    ): List<MediaItem> = when (order) {
        SortOrder.NAME_ASC -> list.sortedWith { a, b ->
            NaturalSortComparator.compare(a.name, b.name)
        }
        SortOrder.NAME_DESC -> list.sortedWith { a, b ->
            NaturalSortComparator.compare(b.name, a.name)
        }
        SortOrder.DATE_DESC -> list.sortedWith(
            compareByDescending<MediaItem> { it.lastModified }
                .thenComparator { a, b -> NaturalSortComparator.compare(a.name, b.name) },
        )
        SortOrder.DATE_ASC -> list.sortedWith(
            compareBy<MediaItem> { it.lastModified }
                .thenComparator { a, b -> NaturalSortComparator.compare(a.name, b.name) },
        )
    }

    fun refreshCurrentRoot() {
        scope.launch {
            libraryRepository.refreshRoot(rootPath, forceFullScan = true)
            if (!isCbz) {
                looseMedia.value = libraryRepository.getLooseMedia(currentPath, sortOrder.value)
            }
        }
    }

    fun dispose() {
        scope.cancel()
    }
}
