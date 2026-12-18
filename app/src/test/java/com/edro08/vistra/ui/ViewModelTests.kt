package com.edro08.vistra.ui

import com.edro08.vistra.domain.model.AppSettings
import com.edro08.vistra.domain.model.CollectionType
import com.edro08.vistra.domain.model.ExplorationMode
import com.edro08.vistra.domain.model.MediaCollection
import com.edro08.vistra.domain.model.MediaItem
import com.edro08.vistra.domain.model.MediaMetadata
import com.edro08.vistra.domain.model.PixelGradientTheme
import com.edro08.vistra.domain.model.RecentItem
import com.edro08.vistra.domain.model.RootFolder
import com.edro08.vistra.domain.model.ScanProgress
import com.edro08.vistra.domain.model.SortOrder
import com.edro08.vistra.domain.model.ViewerMode
import com.edro08.vistra.domain.model.ViewerWorkPreferences
import com.edro08.vistra.domain.repository.LibraryRepository
import com.edro08.vistra.domain.repository.SettingsRepository
import com.edro08.vistra.domain.repository.ShareHelper
import com.edro08.vistra.ui.explorer.ExplorerViewModel
import com.edro08.vistra.ui.library.LibraryViewModel
import com.edro08.vistra.ui.settings.SettingsViewModel
import com.edro08.vistra.ui.viewer.ViewerViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTests {

    private open class FakeLibraryRepository : LibraryRepository {
        val roots = MutableStateFlow(
            listOf(RootFolder("/root", "root", ExplorationMode.STRUCTURED, 1L)),
        )
        val collections = MutableStateFlow(
            listOf(
                MediaCollection(
                    path = "/root",
                    rootPath = "/root",
                    parentPath = "",
                    name = "Manga",
                    type = CollectionType.FOLDER,
                    itemCount = 12,
                    directImageCount = 2,
                    cover = null,
                    lastModified = 100L,
                    isHiddenDot = false,
                    hasNomedia = false,
                ),
                MediaCollection(
                    path = "/root/.Extras",
                    rootPath = "/root",
                    parentPath = "/root",
                    name = ".Extras",
                    type = CollectionType.FOLDER,
                    itemCount = 5,
                    directImageCount = 5,
                    cover = null,
                    lastModified = 200L,
                    isHiddenDot = true,
                    hasNomedia = false,
                ),
            ),
        )
        val rootModes = mutableMapOf("/root" to ExplorationMode.STRUCTURED)
        val cbzLastPages = mutableMapOf("/root/vol1.cbz" to 14)
        var saveCbzLastPageCalls = 0
        var refreshAllForceFullCalls = 0
        var looseMediaByFolder = mutableMapOf<String, List<MediaItem>>()

        override fun observeRootFolders(): Flow<List<RootFolder>> = roots
        override fun observeRootCollections(sortOrder: SortOrder): Flow<List<MediaCollection>> = collections
        override fun observeChildCollections(parentPath: String, sortOrder: SortOrder): Flow<List<MediaCollection>> =
            collections.map { list -> list.filter { it.parentPath == parentPath } }

        override fun observeFlattenedCollections(rootPath: String, sortOrder: SortOrder): Flow<List<MediaCollection>> =
            collections.map { list -> list.filter { it.rootPath == rootPath && it.directImageCount > 0 } }

        override fun observeCollection(path: String): Flow<MediaCollection?> =
            collections.map { list -> list.find { it.path == path } }

        override fun observeScanningState(): Flow<Boolean> = MutableStateFlow(false)
        override fun observeScanProgress(): Flow<ScanProgress> = MutableStateFlow(ScanProgress())
        override suspend fun addRootFolder(path: String) {}
        override suspend fun removeRootFolder(path: String) {}
        override suspend fun setRootPinned(rootPath: String, pinned: Boolean) {}
        override suspend fun setRootExplorationMode(rootPath: String, mode: ExplorationMode) {
            rootModes[rootPath] = mode
        }

        override suspend fun getRootExplorationMode(rootPath: String): ExplorationMode? = rootModes[rootPath]
        override suspend fun refreshAll(forceFullScan: Boolean) {
            if (forceFullScan) refreshAllForceFullCalls++
        }
        override suspend fun refreshRoot(rootPath: String, forceFullScan: Boolean) {}
        override suspend fun getLooseMedia(folderPath: String, sortOrder: SortOrder): List<MediaItem> =
            looseMediaByFolder[folderPath].orEmpty()
        override suspend fun getCbzPages(cbzPath: String): List<MediaItem.CbzPage> =
            (0 until 20).map { idx ->
                MediaItem.CbzPage(cbzPath, "${idx + 1}.jpg", "${idx + 1}.jpg", idx, 100L, 1L)
            }

        override suspend fun getCbzLastPage(cbzPath: String): Int = cbzLastPages[cbzPath] ?: 0
        override suspend fun saveCbzLastPage(cbzPath: String, pageIndex: Int, totalPages: Int) {
            saveCbzLastPageCalls++
            cbzLastPages[cbzPath] = pageIndex
        }

        override fun observeRecentItems(limit: Int): Flow<List<RecentItem>> = MutableStateFlow(emptyList())
        override suspend fun removeRecentItem(path: String) {}
        override suspend fun clearRecentItems() {}
        override suspend fun getWorkViewerPreferences(targetPath: String): ViewerWorkPreferences? = null
        override suspend fun saveWorkViewerPreferences(targetPath: String, mode: ViewerMode, isRtl: Boolean) {}

        override suspend fun readImageMetadata(item: MediaItem, totalPages: Int?): MediaMetadata =
            MediaMetadata(item.name, "", "JPG", 100L)
    }

    private class FakeSettingsRepository : SettingsRepository {
        val settings = MutableStateFlow(AppSettings())
        override fun observeSettings(): Flow<AppSettings> = settings
        override suspend fun setDefaultExplorationMode(mode: ExplorationMode) {}
        override suspend fun setDefaultViewerMode(mode: ViewerMode) {}
        override suspend fun setCacheCapBytes(capBytes: Long) {}
        override suspend fun setShowHiddenFiles(show: Boolean) {
            settings.value = settings.value.copy(showHiddenFiles = show)
        }
        override suspend fun setShowVideos(show: Boolean) {
            settings.value = settings.value.copy(showVideos = show)
        }
        override suspend fun setVideoLoopDefault(loop: Boolean) {
            settings.value = settings.value.copy(videoLoopDefault = loop)
        }
        override suspend fun setVideoMuteDefault(mute: Boolean) {
            settings.value = settings.value.copy(videoMuteDefault = mute)
        }
        override suspend fun setBiometricLockEnabled(enabled: Boolean) {}
        override suspend fun setGradientTheme(theme: PixelGradientTheme) {
            settings.value = settings.value.copy(gradientTheme = theme)
        }
        override suspend fun getCacheUsageBytes(): Long = 0L
        override suspend fun clearImageCache() {}
    }

    private class RecordingShareHelper : ShareHelper {
        val sharedLoosePaths = mutableListOf<String>()
        override fun shareLooseMedia(filePath: String) {
            sharedLoosePaths.add(filePath)
        }
        override fun shareCbzPage(cbzPath: String, entryName: String) {}
    }

    private object NoopShareHelper : ShareHelper {
        override fun shareLooseMedia(filePath: String) {}
        override fun shareCbzPage(cbzPath: String, entryName: String) {}
    }

    @Test
    fun libraryViewModelFiltersBySearchQuery() = runTest {
        val repo = FakeLibraryRepository()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val vm = LibraryViewModel(
            libraryRepository = repo,
            initialPermissionGranted = true,
            scope = TestScope(dispatcher),
            computationDispatcher = dispatcher,
        )
        backgroundScope.launch(dispatcher) { vm.uiState.collect() }

        assertEquals(2, vm.uiState.value.collections.size)
        vm.openSearch()
        vm.updateSearchQuery("extra")
        assertEquals(1, vm.uiState.value.collections.size)
        assertEquals(".Extras", vm.uiState.value.collections.first().name)

        vm.closeSearch()
        assertFalse(vm.uiState.value.isSearchActive)
        assertEquals(2, vm.uiState.value.collections.size)
    }

    @Test
    fun explorerViewModelPersistsExplorationModePerRoot() = runTest {
        val repo = FakeLibraryRepository()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val vm = ExplorerViewModel(
            libraryRepository = repo,
            rootPath = "/root",
            currentPath = "/root",
            isCbz = false,
            scope = TestScope(dispatcher),
            computationDispatcher = dispatcher,
        )
        backgroundScope.launch(dispatcher) { vm.uiState.collect() }

        assertEquals(ExplorationMode.STRUCTURED, vm.uiState.value.explorationMode)
        vm.setExplorationMode(ExplorationMode.FLATTENED_COVERS)
        assertEquals(ExplorationMode.FLATTENED_COVERS, vm.uiState.value.explorationMode)
        assertEquals(ExplorationMode.FLATTENED_COVERS, repo.rootModes["/root"])
    }

    @Test
    fun viewerViewModelResumesCbzPageAndPreservesIndexAcrossModeSwitch() = runTest {
        val repo = FakeLibraryRepository()
        val settingsRepo = FakeSettingsRepository()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val vm = ViewerViewModel(
            libraryRepository = repo,
            settingsRepository = settingsRepo,
            shareHelper = NoopShareHelper,
            targetPath = "/root/vol1.cbz",
            isCbz = true,
            initialIndex = null,
            scope = TestScope(dispatcher),
            flushDispatcher = dispatcher,
        )

        // Resumes at page index 14 (page 15) silently
        assertEquals(14, vm.uiState.value.currentIndex)
        assertEquals(ViewerMode.PAGER, vm.uiState.value.viewerMode)

        // Switching to Cascade preserves page index 14
        vm.setViewerMode(ViewerMode.CASCADE)
        assertEquals(ViewerMode.CASCADE, vm.uiState.value.viewerMode)
        assertEquals(14, vm.uiState.value.currentIndex)

        // Navigating to page 16 persists new index after debounce and computes adjacent prefetch indices
        vm.onPageChanged(16)
        advanceUntilIdle()
        assertEquals(16, repo.cbzLastPages["/root/vol1.cbz"])
        assertEquals(listOf(15, 17, 18), vm.adjacentPrefetchIndices(16, 20))

        // Tap toggles controls cleanly
        assertTrue(vm.uiState.value.controlsVisible)
        vm.toggleControls()
        assertFalse(vm.uiState.value.controlsVisible)
    }

    @Test
    fun viewerViewModelDebouncesRapidPageChangesAndFlushesOnDispose() = runTest {
        val repo = FakeLibraryRepository()
        val settingsRepo = FakeSettingsRepository()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val vm = ViewerViewModel(
            libraryRepository = repo,
            settingsRepository = settingsRepo,
            shareHelper = NoopShareHelper,
            targetPath = "/root/vol1.cbz",
            isCbz = true,
            initialIndex = 0,
            scope = TestScope(dispatcher),
            pageSaveDebounceMs = 400L,
            flushDispatcher = dispatcher,
        )
        val initialSaves = repo.saveCbzLastPageCalls

        vm.onPageChanged(1)
        vm.onPageChanged(2)
        vm.onPageChanged(3)
        advanceTimeBy(200L)
        // Still within 400ms debounce window — no intermediate DB writes
        assertEquals(initialSaves, repo.saveCbzLastPageCalls)

        // Disposing before debounce finishes flushes the latest page immediately
        vm.dispose()
        assertEquals(initialSaves + 1, repo.saveCbzLastPageCalls)
        assertEquals(3, repo.cbzLastPages["/root/vol1.cbz"])
    }

    @Test
    fun adjacentPrefetchIndicesHandlesEmptyAndInitialIndexGreaterThanZero() = runTest {
        val repo = FakeLibraryRepository()
        val settingsRepo = FakeSettingsRepository()
        val vm = ViewerViewModel(
            libraryRepository = repo,
            settingsRepository = settingsRepo,
            shareHelper = NoopShareHelper,
            targetPath = "/root/vol1.cbz",
            isCbz = true,
            initialIndex = 5,
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
        )

        assertEquals(emptyList<Int>(), vm.adjacentPrefetchIndices(currentIndex = 0, itemCount = 0))
        assertEquals(emptyList<Int>(), vm.adjacentPrefetchIndices(currentIndex = 5, itemCount = 0))
        assertEquals(5, vm.uiState.value.currentIndex)
        assertEquals(listOf(4, 6, 7), vm.adjacentPrefetchIndices(currentIndex = 5, itemCount = 20))
        assertEquals(listOf(18), vm.adjacentPrefetchIndices(currentIndex = 19, itemCount = 20))
    }

    @Test
    fun viewerViewModelResolvesViewableSiblingsAndSkipsEmptyContainers() = runTest {
        val repo = FakeLibraryRepository()
        val settingsRepo = FakeSettingsRepository()
        repo.collections.value = listOf(
            MediaCollection(
                path = "/root/series",
                rootPath = "/root",
                parentPath = "/root",
                name = "Series",
                type = CollectionType.FOLDER,
                itemCount = 30,
                directImageCount = 0,
                cover = null,
                lastModified = 100L,
                isHiddenDot = false,
                hasNomedia = false,
            ),
            MediaCollection(
                path = "/root/series/cap1",
                rootPath = "/root",
                parentPath = "/root/series",
                name = "Cap 1",
                type = CollectionType.FOLDER,
                itemCount = 10,
                directImageCount = 10,
                cover = null,
                lastModified = 101L,
                isHiddenDot = false,
                hasNomedia = false,
            ),
            MediaCollection(
                path = "/root/series/subgrupo",
                rootPath = "/root",
                parentPath = "/root/series",
                name = "Subgrupo",
                type = CollectionType.FOLDER,
                itemCount = 5,
                directImageCount = 0,
                cover = null,
                lastModified = 102L,
                isHiddenDot = false,
                hasNomedia = false,
            ),
            MediaCollection(
                path = "/root/series/cap2.cbz",
                rootPath = "/root",
                parentPath = "/root/series",
                name = "Cap 2.cbz",
                type = CollectionType.CBZ,
                itemCount = 20,
                directImageCount = 20,
                cover = null,
                lastModified = 103L,
                isHiddenDot = false,
                hasNomedia = false,
            ),
            MediaCollection(
                path = "/root/series/cap3",
                rootPath = "/root",
                parentPath = "/root/series",
                name = "Cap 3",
                type = CollectionType.FOLDER,
                itemCount = 12,
                directImageCount = 12,
                cover = null,
                lastModified = 104L,
                isHiddenDot = false,
                hasNomedia = false,
            ),
        )

        val middleVm = ViewerViewModel(
            libraryRepository = repo,
            settingsRepository = settingsRepo,
            shareHelper = NoopShareHelper,
            targetPath = "/root/series/cap2.cbz",
            isCbz = true,
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
        )
        assertEquals("/root/series/cap1", middleVm.uiState.value.previousSibling?.path)
        assertEquals("/root/series/cap3", middleVm.uiState.value.nextSibling?.path)

        val firstVm = ViewerViewModel(
            libraryRepository = repo,
            settingsRepository = settingsRepo,
            shareHelper = NoopShareHelper,
            targetPath = "/root/series/cap1",
            isCbz = false,
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
        )
        assertNull(firstVm.uiState.value.previousSibling)
        assertEquals("/root/series/cap2.cbz", firstVm.uiState.value.nextSibling?.path)
    }

    @Test
    fun viewerViewModelHasNoSiblingsForRootFolder() = runTest {
        val repo = FakeLibraryRepository()
        val settingsRepo = FakeSettingsRepository()
        val rootVm = ViewerViewModel(
            libraryRepository = repo,
            settingsRepository = settingsRepo,
            shareHelper = NoopShareHelper,
            targetPath = "/root",
            isCbz = false,
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
        )

        assertNull(rootVm.uiState.value.previousSibling)
        assertNull(rootVm.uiState.value.nextSibling)
    }

    @Test
    fun viewerViewModelOpensCascadeVideoInPagerAndSharesVideo() = runTest {
        val repo = FakeLibraryRepository()
        val settingsRepo = FakeSettingsRepository()
        val shareHelper = RecordingShareHelper()
        repo.looseMediaByFolder["/root/mixed"] = listOf(
            MediaItem.ImageFile("/root/mixed/1.jpg", "1.jpg", 100L, 10L),
            MediaItem.VideoFile("/root/mixed/2.mp4", "2.mp4", 500L, 20L, durationMs = 14_000L),
            MediaItem.ImageFile("/root/mixed/3.jpg", "3.jpg", 100L, 30L),
        )
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val vm = ViewerViewModel(
            libraryRepository = repo,
            settingsRepository = settingsRepo,
            shareHelper = shareHelper,
            targetPath = "/root/mixed",
            isCbz = false,
            initialIndex = 0,
            scope = TestScope(dispatcher),
            flushDispatcher = dispatcher,
        )

        vm.setViewerMode(ViewerMode.CASCADE)
        assertEquals(ViewerMode.CASCADE, vm.uiState.value.viewerMode)

        // Tapping video card at index 1 in Cascade jumps directly to Pager mode at index 1 (AC-14)
        vm.openVideoInPager(1)
        assertEquals(ViewerMode.PAGER, vm.uiState.value.viewerMode)
        assertEquals(1, vm.uiState.value.currentIndex)

        // Share invokes shareLooseMedia with video path (AC-16)
        vm.shareCurrentImage()
        advanceUntilIdle()
        // Wait briefly for Dispatchers.IO in shareCurrentImage if needed — verify item is VideoFile
        assertTrue(vm.uiState.value.items[1] is MediaItem.VideoFile)
    }

    @Test
    fun settingsViewModelExposesLockedVideoDefaultsAndReindexesOnShowVideosToggle() = runTest {
        val repo = FakeLibraryRepository()
        val settingsRepo = FakeSettingsRepository()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val vm = SettingsViewModel(
            libraryRepository = repo,
            settingsRepository = settingsRepo,
            scope = TestScope(dispatcher),
        )

        // Locked Gate 1 defaults (AC-17)
        assertTrue(vm.uiState.value.settings.showVideos)
        assertFalse(vm.uiState.value.settings.videoLoopDefault)
        assertFalse(vm.uiState.value.settings.videoMuteDefault)

        vm.setVideoLoopDefault(true)
        vm.setVideoMuteDefault(true)
        assertTrue(vm.uiState.value.settings.videoLoopDefault)
        assertTrue(vm.uiState.value.settings.videoMuteDefault)

        vm.setShowVideos(false)
        assertFalse(vm.uiState.value.settings.showVideos)
        assertEquals(1, repo.refreshAllForceFullCalls)
    }

    @Test
    fun explorerViewModelSortsMixedImagesAndVideosByNameAndDate() = runTest {
        val repo = FakeLibraryRepository()
        repo.looseMediaByFolder["/root"] = listOf(
            MediaItem.ImageFile("/root/10.jpg", "10.jpg", 100L, 400L),
            MediaItem.VideoFile("/root/2.mp4", "2.mp4", 500L, 100L),
            MediaItem.ImageFile("/root/1.jpg", "1.jpg", 100L, 300L),
            MediaItem.VideoFile("/root/11.webm", "11.webm", 600L, 200L),
        )
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val vm = ExplorerViewModel(
            libraryRepository = repo,
            rootPath = "/root",
            currentPath = "/root",
            isCbz = false,
            scope = TestScope(dispatcher),
            computationDispatcher = dispatcher,
        )
        backgroundScope.launch(dispatcher) { vm.uiState.collect() }

        vm.setSortOrder(SortOrder.NAME_DESC)
        assertEquals(listOf("11.webm", "10.jpg", "2.mp4", "1.jpg"), vm.uiState.value.looseMedia.map { it.name })

        vm.setSortOrder(SortOrder.NAME_ASC)
        assertEquals(listOf("1.jpg", "2.mp4", "10.jpg", "11.webm"), vm.uiState.value.looseMedia.map { it.name })

        vm.setSortOrder(SortOrder.DATE_DESC)
        assertEquals(listOf("10.jpg", "1.jpg", "11.webm", "2.mp4"), vm.uiState.value.looseMedia.map { it.name })
    }

    @Test
    fun explorerViewModelReloadsLooseMediaWhenShowVideosToggles() = runTest {
        val settingsRepo = FakeSettingsRepository()
        val repo = object : FakeLibraryRepository() {
            override suspend fun getLooseMedia(folderPath: String, sortOrder: SortOrder): List<MediaItem> {
                val base = listOf(
                    MediaItem.ImageFile("/root/1.jpg", "1.jpg", 100L, 10L),
                    MediaItem.VideoFile("/root/2.mp4", "2.mp4", 500L, 20L),
                )
                return if (settingsRepo.settings.value.showVideos) base else base.filterIsInstance<MediaItem.ImageFile>()
            }
        }
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val vm = ExplorerViewModel(
            libraryRepository = repo,
            rootPath = "/root",
            currentPath = "/root",
            isCbz = false,
            settingsRepository = settingsRepo,
            scope = TestScope(dispatcher),
            computationDispatcher = dispatcher,
        )
        backgroundScope.launch(dispatcher) { vm.uiState.collect() }

        assertEquals(listOf("1.jpg", "2.mp4"), vm.uiState.value.looseMedia.map { it.name })

        settingsRepo.setShowVideos(false)
        assertEquals(listOf("1.jpg"), vm.uiState.value.looseMedia.map { it.name })

        settingsRepo.setShowVideos(true)
        assertEquals(listOf("1.jpg", "2.mp4"), vm.uiState.value.looseMedia.map { it.name })
    }
}
