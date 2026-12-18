package com.edro08.vistra.domain.model

enum class ExplorationMode {
    STRUCTURED,
    FLATTENED_COVERS,
}

enum class SortOrder {
    NAME_ASC,
    NAME_DESC,
    DATE_DESC,
    DATE_ASC,
}

enum class ViewerMode {
    PAGER,
    CASCADE,
    DOUBLE_PAGE,
}

enum class CollectionType {
    FOLDER,
    CBZ,
}

enum class MediaKind {
    IMAGE,
    VIDEO,
}

data class RootFolder(
    val path: String,
    val displayName: String,
    val explorationMode: ExplorationMode,
    val addedAt: Long,
    val isPinned: Boolean = false,
)

data class CbzPageKey(
    val cbzPath: String,
    val entryName: String,
    val lastModified: Long,
) {
    fun cacheKey(): String = "cbz::$cbzPath::$lastModified::$entryName"
}

data class LooseThumbnailKey(
    val filePath: String,
    val lastModified: Long,
) {
    fun cacheKey(): String = "thumb::$filePath::$lastModified"
}

data class VideoThumbnailKey(
    val filePath: String,
    val lastModified: Long,
) {
    fun cacheKey(): String = "vthumb::$filePath::$lastModified"
}

data class ScanProgress(
    val isScanning: Boolean = false,
    val currentFolderName: String = "",
    val scannedItems: Int = 0,
)

sealed interface CoverSource {
    data class FileCover(
        val filePath: String,
        val lastModified: Long = 0L,
    ) : CoverSource
    data class VideoCover(
        val filePath: String,
        val lastModified: Long = 0L,
    ) : CoverSource
    data class CbzCover(
        val cbzPath: String,
        val entryName: String,
        val lastModified: Long,
    ) : CoverSource
}

data class MediaCollection(
    val path: String,
    val rootPath: String,
    val parentPath: String,
    val name: String,
    val type: CollectionType,
    val itemCount: Int,
    val directImageCount: Int,
    val cover: CoverSource?,
    val lastModified: Long,
    val isHiddenDot: Boolean,
    val hasNomedia: Boolean,
)

sealed interface MediaItem {
    val name: String
    val lastModified: Long
    val kind: MediaKind

    data class ImageFile(
        val path: String,
        override val name: String,
        val sizeBytes: Long,
        override val lastModified: Long,
    ) : MediaItem {
        override val kind: MediaKind get() = MediaKind.IMAGE
    }

    data class VideoFile(
        val path: String,
        override val name: String,
        val sizeBytes: Long,
        override val lastModified: Long,
        val durationMs: Long? = null,
    ) : MediaItem {
        override val kind: MediaKind get() = MediaKind.VIDEO
    }

    data class CbzPage(
        val cbzPath: String,
        val entryName: String,
        override val name: String,
        val pageIndex: Int,
        val sizeBytes: Long,
        override val lastModified: Long,
    ) : MediaItem {
        override val kind: MediaKind get() = MediaKind.IMAGE
    }
}

data class CbzPageEntry(
    val entryName: String,
    val displayName: String,
    val pageIndex: Int,
    val compressedSize: Long,
    val uncompressedSize: Long,
)

data class MediaMetadata(
    val name: String,
    val path: String,
    val format: String,
    val sizeBytes: Long,
    val widthPx: Int? = null,
    val heightPx: Int? = null,
    val pageCount: Int? = null,
    val currentPage: Int? = null,
    val durationMs: Long? = null,
    val isVideo: Boolean = false,
)

data class ViewerWorkPreferences(
    val viewerMode: ViewerMode,
    val isRtl: Boolean,
)

data class RecentItem(
    val collection: MediaCollection,
    val lastPageIndex: Int,
    val totalPages: Int,
    val updatedAt: Long,
)

enum class PixelGradientTheme(val displayName: String) {
    ARGON("Argon"),
    JSHINE("JShine"),
    NEUROMANCER("Neuromancer"),
    BY_DESIGN("By Design"),
    MAGIC("Magic"),
    BLEEM("Bleem"),
}

data class AppSettings(
    val defaultExplorationMode: ExplorationMode = ExplorationMode.STRUCTURED,
    val defaultViewerMode: ViewerMode = ViewerMode.PAGER,
    val cacheCapBytes: Long = DEFAULT_CACHE_CAP_BYTES,
    val showHiddenFiles: Boolean = true,
    val showVideos: Boolean = true,
    val videoLoopDefault: Boolean = false,
    val videoMuteDefault: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val gradientTheme: PixelGradientTheme = PixelGradientTheme.ARGON,
) {
    companion object {
        const val DEFAULT_CACHE_CAP_BYTES: Long = 512L * 1024L * 1024L
    }
}
