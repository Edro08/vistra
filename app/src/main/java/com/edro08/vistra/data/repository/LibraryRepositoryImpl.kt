package com.edro08.vistra.data.repository

import com.edro08.vistra.data.db.CbzProgressDao
import com.edro08.vistra.data.db.CbzProgressEntity
import com.edro08.vistra.data.db.MediaCollectionDao
import com.edro08.vistra.data.db.MediaCollectionEntity
import com.edro08.vistra.data.db.RootFolderDao
import com.edro08.vistra.data.db.RootFolderEntity
import com.edro08.vistra.data.db.SettingsDataStore
import com.edro08.vistra.data.db.ViewerPreferencesDao
import com.edro08.vistra.data.db.ViewerWorkPreferencesEntity
import com.edro08.vistra.data.filesystem.FileMetadataReader
import com.edro08.vistra.data.filesystem.IncrementalScanner
import com.edro08.vistra.domain.model.ExplorationMode
import com.edro08.vistra.domain.model.MediaCollection
import com.edro08.vistra.domain.model.MediaItem
import com.edro08.vistra.domain.model.MediaMetadata
import com.edro08.vistra.domain.model.RecentItem
import com.edro08.vistra.domain.model.RootFolder
import com.edro08.vistra.domain.model.ScanProgress
import com.edro08.vistra.domain.model.SortOrder
import com.edro08.vistra.domain.model.ViewerMode
import com.edro08.vistra.domain.model.ViewerWorkPreferences
import com.edro08.vistra.domain.repository.CbzReader
import com.edro08.vistra.domain.repository.LibraryRepository
import com.edro08.vistra.domain.sort.JunkFilter
import com.edro08.vistra.domain.sort.NaturalSortComparator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class LibraryRepositoryImpl(
    private val rootFolderDao: RootFolderDao,
    private val mediaCollectionDao: MediaCollectionDao,
    private val cbzProgressDao: CbzProgressDao,
    private val viewerPreferencesDao: ViewerPreferencesDao,
    private val settingsDataStore: SettingsDataStore,
    private val cbzReader: CbzReader,
    private val scanner: IncrementalScanner,
) : LibraryRepository {

    private val scanMutex = Mutex()
    private val _isScanning = MutableStateFlow(false)
    private val _scanProgress = MutableStateFlow(ScanProgress())
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun observeRootFolders(): Flow<List<RootFolder>> =
        rootFolderDao.observeAll()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    override fun observeRootCollections(sortOrder: SortOrder): Flow<List<MediaCollection>> =
        mediaCollectionDao.observeRootCollections()
            .map { list -> sortCollections(list.map { it.toDomain() }, sortOrder) }
            .flowOn(Dispatchers.Default)

    override fun observeChildCollections(parentPath: String, sortOrder: SortOrder): Flow<List<MediaCollection>> =
        mediaCollectionDao.observeChildren(parentPath)
            .map { list -> sortCollections(list.map { it.toDomain() }, sortOrder) }
            .flowOn(Dispatchers.Default)

    override fun observeFlattenedCollections(rootPath: String, sortOrder: SortOrder): Flow<List<MediaCollection>> =
        mediaCollectionDao.observeFlattened(rootPath)
            .map { list -> sortCollections(list.map { it.toDomain() }, sortOrder) }
            .flowOn(Dispatchers.Default)

    override fun observeCollection(path: String): Flow<MediaCollection?> =
        mediaCollectionDao.observeByPath(path)
            .map { it?.toDomain() }
            .flowOn(Dispatchers.Default)

    override fun observeScanningState(): Flow<Boolean> = _isScanning.asStateFlow()

    override fun observeScanProgress(): Flow<ScanProgress> = _scanProgress.asStateFlow()

    override suspend fun addRootFolder(path: String) {
        val dir = File(path)
        val normalized = dir.absolutePath
        val defaultMode = settingsDataStore.settingsFlow.first().defaultExplorationMode
        val entity = RootFolderEntity(
            path = normalized,
            displayName = dir.name.ifBlank { normalized },
            explorationMode = defaultMode.name,
            addedAt = System.currentTimeMillis(),
        )
        rootFolderDao.upsert(entity)
        _isScanning.value = true
        _scanProgress.value = ScanProgress(isScanning = true, currentFolderName = entity.displayName, scannedItems = 0)
        repoScope.launch {
            refreshRoot(normalized, forceFullScan = false)
        }
    }

    override suspend fun removeRootFolder(path: String) {
        withContext(Dispatchers.IO) {
            mediaCollectionDao.deleteByRootPath(path)
            rootFolderDao.deleteByPath(path)
        }
    }

    override suspend fun setRootPinned(rootPath: String, pinned: Boolean) {
        rootFolderDao.updatePinned(rootPath, pinned)
    }

    override suspend fun setRootExplorationMode(rootPath: String, mode: ExplorationMode) {
        rootFolderDao.updateExplorationMode(rootPath, mode.name)
    }

    override suspend fun getRootExplorationMode(rootPath: String): ExplorationMode? =
        rootFolderDao.getByPath(rootPath)?.toDomain()?.explorationMode

    override suspend fun refreshAll(forceFullScan: Boolean) {
        val roots = withContext(Dispatchers.IO) { rootFolderDao.getAll() }
        for (root in roots) {
            refreshRoot(root.path, forceFullScan)
        }
    }

    override suspend fun refreshRoot(rootPath: String, forceFullScan: Boolean) {
        scanMutex.withLock {
            val rootFile = File(rootPath)
            _isScanning.value = true
            _scanProgress.value = ScanProgress(
                isScanning = true,
                currentFolderName = rootFile.name.ifBlank { rootPath },
                scannedItems = 0,
            )
            try {
                withContext(Dispatchers.IO) {
                    val existing = mediaCollectionDao.getByRootPath(rootPath)
                        .associate { it.path to it.toDomain() }
                    val settings = settingsDataStore.settingsFlow.first()
                    val result = scanner.scanRoot(
                        rootDir = rootFile,
                        existingByPath = existing,
                        forceFullScan = forceFullScan,
                        includeHidden = settings.showHiddenFiles,
                        includeVideos = settings.showVideos,
                        onProgress = { folderName, count ->
                            _scanProgress.value = ScanProgress(
                                isScanning = true,
                                currentFolderName = folderName,
                                scannedItems = count,
                            )
                        },
                    )
                    val entities = result.collections.map { MediaCollectionEntity.fromDomain(it) }
                    mediaCollectionDao.replaceRootCollections(rootPath, entities)
                }
            } finally {
                _isScanning.value = false
                _scanProgress.value = ScanProgress(isScanning = false)
            }
        }
    }

    override suspend fun getLooseMedia(folderPath: String, sortOrder: SortOrder): List<MediaItem> =
        withContext(Dispatchers.IO) {
            val dir = File(folderPath)
            if (!dir.isDirectory || !dir.canRead()) return@withContext emptyList()
            val settings = settingsDataStore.settingsFlow.first()
            val includeHidden = settings.showHiddenFiles
            val includeVideos = settings.showVideos
            val files = dir.listFiles()?.filter { file ->
                file.isFile &&
                    (includeHidden || !file.name.startsWith(".")) &&
                    JunkFilter.isValidMediaFileName(file.name, includeVideos)
            }.orEmpty()

            val items: List<MediaItem> = files.map { file ->
                if (JunkFilter.isSupportedVideoExtension(file.name)) {
                    MediaItem.VideoFile(
                        path = file.absolutePath,
                        name = file.name,
                        sizeBytes = file.length(),
                        lastModified = file.lastModified(),
                    )
                } else {
                    MediaItem.ImageFile(
                        path = file.absolutePath,
                        name = file.name,
                        sizeBytes = file.length(),
                        lastModified = file.lastModified(),
                    )
                }
            }
            sortMediaItems(items, sortOrder)
        }

    override suspend fun getCbzPages(cbzPath: String): List<MediaItem.CbzPage> =
        withContext(Dispatchers.IO) {
            val cbzFile = File(cbzPath)
            val lastMod = cbzFile.lastModified()
            cbzReader.getPages(cbzFile).map { entry ->
                MediaItem.CbzPage(
                    cbzPath = cbzPath,
                    entryName = entry.entryName,
                    name = entry.displayName,
                    pageIndex = entry.pageIndex,
                    sizeBytes = entry.uncompressedSize,
                    lastModified = lastMod,
                )
            }
        }

    override suspend fun getCbzLastPage(cbzPath: String): Int =
        withContext(Dispatchers.IO) {
            cbzProgressDao.getByPath(cbzPath)?.lastPageIndex ?: 0
        }

    override suspend fun saveCbzLastPage(cbzPath: String, pageIndex: Int, totalPages: Int) {
        withContext(Dispatchers.IO) {
            cbzProgressDao.upsert(
                CbzProgressEntity(
                    cbzPath = cbzPath,
                    lastPageIndex = pageIndex.coerceAtLeast(0),
                    totalPages = totalPages.coerceAtLeast(0),
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    override fun observeRecentItems(limit: Int): Flow<List<RecentItem>> =
        cbzProgressDao.observeRecentWithCollections(limit).map { rows ->
            rows.map { row ->
                RecentItem(
                    collection = row.collection.toDomain(),
                    lastPageIndex = row.lastPageIndex,
                    totalPages = row.totalPages,
                    updatedAt = row.updatedAt,
                )
            }
        }.flowOn(Dispatchers.Default)

    override suspend fun removeRecentItem(path: String) {
        cbzProgressDao.deleteByPath(path)
    }

    override suspend fun clearRecentItems() {
        cbzProgressDao.clearAll()
    }

    override suspend fun getWorkViewerPreferences(targetPath: String): ViewerWorkPreferences? =
        withContext(Dispatchers.IO) {
            viewerPreferencesDao.getByPath(targetPath)?.let { entity ->
                val mode = runCatching { ViewerMode.valueOf(entity.viewerMode) }
                    .getOrDefault(ViewerMode.PAGER)
                ViewerWorkPreferences(viewerMode = mode, isRtl = entity.isRtl)
            }
        }

    override suspend fun saveWorkViewerPreferences(
        targetPath: String,
        mode: ViewerMode,
        isRtl: Boolean,
    ) {
        withContext(Dispatchers.IO) {
            viewerPreferencesDao.upsert(
                ViewerWorkPreferencesEntity(
                    targetPath = targetPath,
                    viewerMode = mode.name,
                    isRtl = isRtl,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    override suspend fun readImageMetadata(item: MediaItem, totalPages: Int?): MediaMetadata =
        withContext(Dispatchers.IO) {
            FileMetadataReader.readMetadata(item, cbzReader, totalPages)
        }

    private fun sortCollections(
        list: List<MediaCollection>,
        sortOrder: SortOrder,
    ): List<MediaCollection> = when (sortOrder) {
        SortOrder.NAME_ASC -> list.sortedWith { a, b ->
            NaturalSortComparator.compare(a.name, b.name)
        }
        SortOrder.NAME_DESC -> list.sortedWith { a, b ->
            NaturalSortComparator.compare(b.name, a.name)
        }
        SortOrder.DATE_DESC -> list.sortedWith(
            compareByDescending<MediaCollection> { it.lastModified }
                .thenComparator { a, b -> NaturalSortComparator.compare(a.name, b.name) },
        )
        SortOrder.DATE_ASC -> list.sortedWith(
            compareBy<MediaCollection> { it.lastModified }
                .thenComparator { a, b -> NaturalSortComparator.compare(a.name, b.name) },
        )
    }

    private fun sortMediaItems(
        list: List<MediaItem>,
        sortOrder: SortOrder,
    ): List<MediaItem> = when (sortOrder) {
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
}
