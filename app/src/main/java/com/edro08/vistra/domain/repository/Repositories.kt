package com.edro08.vistra.domain.repository

import com.edro08.vistra.domain.model.AppSettings
import com.edro08.vistra.domain.model.CbzPageEntry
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
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.io.InputStream

interface CbzReader {
    fun getCoverAndCount(cbzFile: File): Pair<String?, Int>
    fun getPages(cbzFile: File): List<CbzPageEntry>
    fun openPageStream(cbzFile: File, entryName: String): InputStream?
    fun stagePageForShare(cbzFile: File, entryName: String): File?
    fun clearMemoryCache()
}

interface LibraryRepository {
    fun observeRootFolders(): Flow<List<RootFolder>>
    fun observeRootCollections(sortOrder: SortOrder): Flow<List<MediaCollection>>
    fun observeChildCollections(parentPath: String, sortOrder: SortOrder): Flow<List<MediaCollection>>
    fun observeFlattenedCollections(rootPath: String, sortOrder: SortOrder): Flow<List<MediaCollection>>
    fun observeCollection(path: String): Flow<MediaCollection?>
    fun observeScanningState(): Flow<Boolean>
    fun observeScanProgress(): Flow<ScanProgress>

    suspend fun addRootFolder(path: String)
    suspend fun removeRootFolder(path: String)
    suspend fun setRootPinned(rootPath: String, pinned: Boolean)
    suspend fun setRootExplorationMode(rootPath: String, mode: ExplorationMode)
    suspend fun getRootExplorationMode(rootPath: String): ExplorationMode?

    suspend fun refreshAll(forceFullScan: Boolean = false)
    suspend fun refreshRoot(rootPath: String, forceFullScan: Boolean = false)

    suspend fun getLooseMedia(folderPath: String, sortOrder: SortOrder): List<MediaItem>
    suspend fun getCbzPages(cbzPath: String): List<MediaItem.CbzPage>

    suspend fun getCbzLastPage(cbzPath: String): Int
    suspend fun saveCbzLastPage(cbzPath: String, pageIndex: Int, totalPages: Int)

    fun observeRecentItems(limit: Int = 10): Flow<List<RecentItem>>
    suspend fun removeRecentItem(path: String)
    suspend fun clearRecentItems()

    suspend fun getWorkViewerPreferences(targetPath: String): ViewerWorkPreferences?
    suspend fun saveWorkViewerPreferences(targetPath: String, mode: ViewerMode, isRtl: Boolean)

    suspend fun readImageMetadata(item: MediaItem, totalPages: Int? = null): MediaMetadata
}

interface SettingsRepository {
    fun observeSettings(): Flow<AppSettings>
    suspend fun setDefaultExplorationMode(mode: ExplorationMode)
    suspend fun setDefaultViewerMode(mode: ViewerMode)
    suspend fun setCacheCapBytes(capBytes: Long)
    suspend fun setShowHiddenFiles(show: Boolean)
    suspend fun setShowVideos(show: Boolean)
    suspend fun setVideoLoopDefault(loop: Boolean)
    suspend fun setVideoMuteDefault(mute: Boolean)
    suspend fun setBiometricLockEnabled(enabled: Boolean)
    suspend fun setGradientTheme(theme: PixelGradientTheme)
    suspend fun getCacheUsageBytes(): Long
    suspend fun clearImageCache()
}

interface ShareHelper {
    fun shareLooseMedia(filePath: String)
    fun shareCbzPage(cbzPath: String, entryName: String)
}

interface VideoMetadataProvider {
    suspend fun getDurationMs(filePath: String, lastModified: Long): Long?
    fun peekDurationMs(filePath: String, lastModified: Long): Long?
    suspend fun putMetadata(
        filePath: String,
        lastModified: Long,
        durationMs: Long,
        widthPx: Int?,
        heightPx: Int?,
    )
    fun clearMemoryCache()
}
