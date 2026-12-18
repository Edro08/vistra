package com.edro08.vistra.data.filesystem

import com.edro08.vistra.domain.model.CollectionType
import com.edro08.vistra.domain.model.CoverSource
import com.edro08.vistra.domain.model.MediaCollection
import com.edro08.vistra.domain.repository.CbzReader
import com.edro08.vistra.domain.sort.JunkFilter
import com.edro08.vistra.domain.sort.NaturalSortComparator
import java.io.File

/**
 * Direct `java.io.File` incremental scanner.
 * Traverses dot-prefixed folders (e.g., `.Extras/`) and `.nomedia` directories,
 * excludes OS junk, and reuses cached `.cbz` metadata when `lastModified` is unchanged.
 */
class IncrementalScanner(
    private val cbzReader: CbzReader,
) {
    data class ScanResult(
        val collections: List<MediaCollection>,
    )

    fun scanRoot(
        rootDir: File,
        existingByPath: Map<String, MediaCollection>,
        forceFullScan: Boolean = false,
        includeHidden: Boolean = true,
        includeVideos: Boolean = true,
        onProgress: (folderName: String, scannedItems: Int) -> Unit = { _, _ -> },
    ): ScanResult {
        if (!rootDir.exists() || !rootDir.isDirectory || !rootDir.canRead()) {
            return ScanResult(emptyList())
        }
        if (!includeHidden && rootDir.name.startsWith(".")) {
            return ScanResult(emptyList())
        }
        val rootPath = rootDir.absolutePath
        val collected = mutableListOf<MediaCollection>()
        val counter = intArrayOf(0)
        onProgress(rootDir.name.ifBlank { rootPath }, 0)
        scanDirectory(
            dir = rootDir,
            rootPath = rootPath,
            parentPath = rootDir.parentFile?.absolutePath ?: "",
            existingByPath = existingByPath,
            forceFullScan = forceFullScan,
            includeHidden = includeHidden,
            includeVideos = includeVideos,
            counter = counter,
            onProgress = onProgress,
            out = collected,
        )
        onProgress(rootDir.name.ifBlank { rootPath }, counter[0])
        return ScanResult(collected)
    }

    private fun scanDirectory(
        dir: File,
        rootPath: String,
        parentPath: String,
        existingByPath: Map<String, MediaCollection>,
        forceFullScan: Boolean,
        includeHidden: Boolean,
        includeVideos: Boolean,
        counter: IntArray,
        onProgress: (folderName: String, scannedItems: Int) -> Unit,
        out: MutableList<MediaCollection>,
    ): DirectorySummary {
        val children = dir.listFiles() ?: emptyArray()

        var hasNomedia = false
        val looseMedia = mutableListOf<File>()
        val cbzFiles = mutableListOf<File>()
        val subDirs = mutableListOf<File>()

        for (child in children) {
            val name = child.name
            if (name == ".nomedia") {
                if (child.isFile) hasNomedia = true
                continue
            }
            if (!includeHidden && name.startsWith(".")) {
                continue
            }
            // Classify by filename extension before calling stat() (isDirectory/isFile)
            // to eliminate FUSE stat overhead on the vast majority of media and CBZ entries.
            when {
                JunkFilter.isValidMediaFileName(name, includeVideos) -> looseMedia.add(child)
                JunkFilter.isValidCbzFileName(name) -> cbzFiles.add(child)
                !JunkFilter.isJunkDirectoryName(name) && child.isDirectory -> subDirs.add(child)
            }
        }

        if (!includeHidden && hasNomedia && dir.absolutePath != rootPath) {
            return DirectorySummary(totalItems = 0, cover = null)
        }

        looseMedia.sortWith { a, b -> NaturalSortComparator.compare(a.name, b.name) }
        cbzFiles.sortWith { a, b -> NaturalSortComparator.compare(a.name, b.name) }
        subDirs.sortWith { a, b -> NaturalSortComparator.compare(a.name, b.name) }

        val dirPath = dir.absolutePath
        var totalItems = looseMedia.size
        val prevCount = counter[0]
        counter[0] += looseMedia.size
        if (looseMedia.isNotEmpty() && (counter[0] / 150 > prevCount / 150 || dirPath == rootPath)) {
            onProgress(dir.name.ifBlank { dirPath }, counter[0])
        }
        var fallbackCover: CoverSource? = looseMedia.firstOrNull()?.let { first ->
            if (JunkFilter.isSupportedVideoExtension(first.name)) {
                CoverSource.VideoCover(first.absolutePath, first.lastModified())
            } else {
                CoverSource.FileCover(first.absolutePath, first.lastModified())
            }
        }

        for (cbzFile in cbzFiles) {
            val cbzPath = cbzFile.absolutePath
            val cbzLastMod = cbzFile.lastModified()
            val cached = if (!forceFullScan) existingByPath[cbzPath] else null

            val cbzCollection = if (
                cached != null &&
                cached.type == CollectionType.CBZ &&
                cached.lastModified == cbzLastMod
            ) {
                cached.copy(
                    rootPath = rootPath,
                    parentPath = dirPath,
                    isHiddenDot = cbzFile.name.startsWith('.'),
                    hasNomedia = hasNomedia,
                )
            } else {
                val (coverEntry, pageCount) = cbzReader.getCoverAndCount(cbzFile)
                val cover = coverEntry?.let {
                    CoverSource.CbzCover(
                        cbzPath = cbzPath,
                        entryName = it,
                        lastModified = cbzLastMod,
                    )
                }
                MediaCollection(
                    path = cbzPath,
                    rootPath = rootPath,
                    parentPath = dirPath,
                    name = cbzFile.name,
                    type = CollectionType.CBZ,
                    itemCount = pageCount,
                    directImageCount = pageCount,
                    cover = cover,
                    lastModified = cbzLastMod,
                    isHiddenDot = cbzFile.name.startsWith('.'),
                    hasNomedia = hasNomedia,
                )
            }

            if (cbzCollection.itemCount > 0) {
                out.add(cbzCollection)
                totalItems += cbzCollection.itemCount
                val prevCbzCount = counter[0]
                counter[0] += cbzCollection.itemCount
                if (counter[0] / 150 > prevCbzCount / 150) {
                    onProgress(cbzFile.name, counter[0])
                }
                if (fallbackCover == null) {
                    fallbackCover = cbzCollection.cover
                }
            }
        }

        for (subDir in subDirs) {
            val subSummary = scanDirectory(
                dir = subDir,
                rootPath = rootPath,
                parentPath = dirPath,
                existingByPath = existingByPath,
                forceFullScan = forceFullScan,
                includeHidden = includeHidden,
                includeVideos = includeVideos,
                counter = counter,
                onProgress = onProgress,
                out = out,
            )
            totalItems += subSummary.totalItems
            if (fallbackCover == null) {
                fallbackCover = subSummary.cover
            }
        }

        val isRoot = dirPath == rootPath
        if (isRoot || totalItems > 0) {
            out.add(
                MediaCollection(
                    path = dirPath,
                    rootPath = rootPath,
                    parentPath = parentPath,
                    name = dir.name.ifBlank { dirPath },
                    type = CollectionType.FOLDER,
                    itemCount = totalItems,
                    directImageCount = looseMedia.size,
                    cover = fallbackCover,
                    lastModified = dir.lastModified(),
                    isHiddenDot = dir.name.startsWith('.'),
                    hasNomedia = hasNomedia,
                ),
            )
        }

        return DirectorySummary(totalItems = totalItems, cover = fallbackCover)
    }

    private data class DirectorySummary(
        val totalItems: Int,
        val cover: CoverSource?,
    )
}
