package com.edro08.vistra.data.db

import com.edro08.vistra.domain.model.CollectionType
import com.edro08.vistra.domain.model.CoverSource
import com.edro08.vistra.domain.model.ExplorationMode
import com.edro08.vistra.domain.model.MediaCollection
import com.edro08.vistra.domain.model.RootFolder

data class RootFolderEntity(
    val path: String,
    val displayName: String,
    val explorationMode: String,
    val addedAt: Long,
    val isPinned: Boolean = false,
) {
    fun toDomain(): RootFolder = RootFolder(
        path = path,
        displayName = displayName,
        explorationMode = runCatching { ExplorationMode.valueOf(explorationMode) }
            .getOrDefault(ExplorationMode.STRUCTURED),
        addedAt = addedAt,
        isPinned = isPinned,
    )
}

data class MediaCollectionEntity(
    val path: String,
    val rootPath: String,
    val parentPath: String,
    val name: String,
    val type: String,
    val itemCount: Int,
    val directImageCount: Int,
    val coverKind: String?,
    val coverPath: String?,
    val coverEntry: String?,
    val coverLastModified: Long,
    val lastModified: Long,
    val isHiddenDot: Boolean,
    val hasNomedia: Boolean,
) {
    fun toDomain(): MediaCollection {
        val coverSource = when (coverKind) {
            "FILE" -> coverPath?.let { CoverSource.FileCover(it, coverLastModified) }
            "VIDEO" -> coverPath?.let { CoverSource.VideoCover(it, coverLastModified) }
            "CBZ" -> if (coverPath != null && coverEntry != null) {
                CoverSource.CbzCover(coverPath, coverEntry, coverLastModified)
            } else {
                null
            }
            else -> null
        }
        return MediaCollection(
            path = path,
            rootPath = rootPath,
            parentPath = parentPath,
            name = name,
            type = runCatching { CollectionType.valueOf(type) }.getOrDefault(CollectionType.FOLDER),
            itemCount = itemCount,
            directImageCount = directImageCount,
            cover = coverSource,
            lastModified = lastModified,
            isHiddenDot = isHiddenDot,
            hasNomedia = hasNomedia,
        )
    }

    companion object {
        fun fromDomain(model: MediaCollection): MediaCollectionEntity {
            val (kind, cPath, cEntry, cLastMod) = when (val c = model.cover) {
                is CoverSource.FileCover -> CoverFields("FILE", c.filePath, null, c.lastModified)
                is CoverSource.VideoCover -> CoverFields("VIDEO", c.filePath, null, c.lastModified)
                is CoverSource.CbzCover -> CoverFields("CBZ", c.cbzPath, c.entryName, c.lastModified)
                null -> CoverFields(null, null, null, 0L)
            }
            return MediaCollectionEntity(
                path = model.path,
                rootPath = model.rootPath,
                parentPath = model.parentPath,
                name = model.name,
                type = model.type.name,
                itemCount = model.itemCount,
                directImageCount = model.directImageCount,
                coverKind = kind,
                coverPath = cPath,
                coverEntry = cEntry,
                coverLastModified = cLastMod,
                lastModified = model.lastModified,
                isHiddenDot = model.isHiddenDot,
                hasNomedia = model.hasNomedia,
            )
        }

        private data class CoverFields(
            val kind: String?,
            val path: String?,
            val entry: String?,
            val lastMod: Long,
        )
    }
}

data class CbzProgressEntity(
    val cbzPath: String,
    val lastPageIndex: Int,
    val totalPages: Int,
    val updatedAt: Long,
)

data class ViewerWorkPreferencesEntity(
    val targetPath: String,
    val viewerMode: String,
    val isRtl: Boolean,
    val updatedAt: Long,
)

data class VideoMetadataCacheEntity(
    val path: String,
    val lastModified: Long,
    val durationMs: Long,
    val widthPx: Int?,
    val heightPx: Int?,
)
