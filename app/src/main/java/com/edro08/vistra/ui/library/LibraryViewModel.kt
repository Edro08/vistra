package com.edro08.vistra.ui.library

import com.edro08.vistra.domain.model.AppSettings
import com.edro08.vistra.domain.model.MediaCollection
import com.edro08.vistra.domain.model.MediaItem
import com.edro08.vistra.domain.model.RecentItem
import com.edro08.vistra.domain.model.RootFolder
import com.edro08.vistra.domain.model.ScanProgress
import com.edro08.vistra.domain.model.SortOrder
import com.edro08.vistra.domain.repository.LibraryRepository
import com.edro08.vistra.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibrarySection(
    val rootCollection: MediaCollection,
    val childCollections: List<MediaCollection> = emptyList(),
    val previewItems: List<MediaItem> = emptyList(),
    val isPinned: Boolean = false,
)

data class LibraryUiState(
    val hasStoragePermission: Boolean = false,
    val rootFolders: List<RootFolder> = emptyList(),
    val collections: List<MediaCollection> = emptyList(),
    val sections: List<LibrarySection> = emptyList(),
    val recentItems: List<RecentItem> = emptyList(),
    val sortOrder: SortOrder = SortOrder.NAME_ASC,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(
    private val libraryRepository: LibraryRepository,
    initialPermissionGranted: Boolean = false,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    settingsRepository: SettingsRepository? = null,
    computationDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private val hasPermission = MutableStateFlow(initialPermissionGranted)
    private val sortOrder = MutableStateFlow(SortOrder.NAME_ASC)
    private val searchQuery = MutableStateFlow("")
    private val isSearchActive = MutableStateFlow(false)

    private val collectionsFlow = sortOrder.flatMapLatest { order ->
        libraryRepository.observeRootCollections(order)
    }

    private val settingsFlow: Flow<AppSettings> =
        settingsRepository?.observeSettings() ?: flowOf(AppSettings())

    private val sectionsFlow: Flow<List<LibrarySection>> = combine(
        collectionsFlow,
        sortOrder,
        settingsFlow,
    ) { roots, order, settings ->
        Triple(roots, order, settings.showVideos to settings.showHiddenFiles)
    }.flatMapLatest { (roots, order, _) ->
        if (roots.isEmpty()) {
            flowOf(emptyList())
        } else {
            val perRootFlows = roots.map { rootCol ->
                libraryRepository.observeChildCollections(rootCol.path, order).map { children ->
                    val previews = if (children.isEmpty()) {
                        libraryRepository.getLooseMedia(rootCol.path, order).take(8)
                    } else {
                        emptyList()
                    }
                    LibrarySection(
                        rootCollection = rootCol,
                        childCollections = children.take(10),
                        previewItems = previews,
                    )
                }
            }
            combine(perRootFlows) { it.toList() }
        }
    }

    val isScanning: StateFlow<Boolean> = libraryRepository.observeScanningState()
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false,
        )

    val scanProgress: StateFlow<ScanProgress> = libraryRepository.observeScanProgress()
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ScanProgress(),
        )

    val uiState: StateFlow<LibraryUiState> = combine(
        hasPermission,
        libraryRepository.observeRootFolders(),
        collectionsFlow,
        sectionsFlow,
        sortOrder,
        searchQuery,
        isSearchActive,
        settingsFlow,
        libraryRepository.observeRecentItems(limit = 10),
    ) { values ->
        val perm = values[0] as Boolean
        @Suppress("UNCHECKED_CAST")
        val roots = values[1] as List<RootFolder>
        @Suppress("UNCHECKED_CAST")
        val allCollections = values[2] as List<MediaCollection>
        @Suppress("UNCHECKED_CAST")
        val allSections = values[3] as List<LibrarySection>
        val order = values[4] as SortOrder
        val query = values[5] as String
        val searchOpen = values[6] as Boolean
        val settings = values[7] as AppSettings
        @Suppress("UNCHECKED_CAST")
        val allRecents = values[8] as List<RecentItem>

        val visibleRecents = if (settings.showHiddenFiles) {
            allRecents
        } else {
            allRecents.filterNot { it.collection.isHiddenDot || it.collection.hasNomedia }
        }

        val visibleCollections = if (settings.showHiddenFiles) {
            allCollections
        } else {
            allCollections.filterNot { it.isHiddenDot || it.hasNomedia }
        }

        val pinnedPaths = roots.filter { it.isPinned }.map { it.path }.toSet()

        val visibleSections = allSections
            .let { list ->
                if (settings.showHiddenFiles) {
                    list
                } else {
                    list.mapNotNull { section ->
                        if (section.rootCollection.isHiddenDot || section.rootCollection.hasNomedia) {
                            null
                        } else {
                            section.copy(
                                childCollections = section.childCollections.filterNot {
                                    it.isHiddenDot || it.hasNomedia
                                },
                            )
                        }
                    }
                }
            }
            .map { section -> section.copy(isPinned = section.rootCollection.path in pinnedPaths) }
            .sortedByDescending { it.isPinned }

        val filteredCollections = if (query.isBlank()) {
            visibleCollections
        } else {
            val needle = query.trim().lowercase()
            visibleCollections.filter { it.name.lowercase().contains(needle) }
        }

        val filteredSections = if (query.isBlank()) {
            visibleSections
        } else {
            val needle = query.trim().lowercase()
            visibleSections.mapNotNull { section ->
                val rootMatches = section.rootCollection.name.lowercase().contains(needle)
                if (rootMatches) {
                    section
                } else {
                    val matchingChildren = section.childCollections.filter {
                        it.name.lowercase().contains(needle)
                    }
                    if (matchingChildren.isNotEmpty()) {
                        section.copy(childCollections = matchingChildren, previewItems = emptyList())
                    } else {
                        null
                    }
                }
            }
        }

        LibraryUiState(
            hasStoragePermission = perm,
            rootFolders = roots,
            collections = filteredCollections,
            sections = filteredSections,
            recentItems = visibleRecents,
            sortOrder = order,
            searchQuery = query,
            isSearchActive = searchOpen,
        )
    }.flowOn(computationDispatcher)
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = LibraryUiState(hasStoragePermission = initialPermissionGranted),
        )

    fun onPermissionStatusChanged(granted: Boolean) {
        val wasGranted = hasPermission.value
        hasPermission.value = granted
        if (granted && !wasGranted) {
            refreshAll(forceFullScan = false)
        }
    }

    fun setSortOrder(order: SortOrder) {
        sortOrder.value = order
    }

    fun openSearch() {
        isSearchActive.value = true
    }

    fun closeSearch() {
        isSearchActive.value = false
        searchQuery.value = ""
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun refreshAll(forceFullScan: Boolean = false) {
        scope.launch {
            libraryRepository.refreshAll(forceFullScan)
        }
    }

    fun removeRecentItem(path: String) {
        scope.launch {
            libraryRepository.removeRecentItem(path)
        }
    }

    fun clearRecentItems() {
        scope.launch {
            libraryRepository.clearRecentItems()
        }
    }

    fun togglePinRoot(rootPath: String, currentlyPinned: Boolean) {
        scope.launch {
            libraryRepository.setRootPinned(rootPath, !currentlyPinned)
        }
    }

    fun dispose() {
        scope.cancel()
    }
}
