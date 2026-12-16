package com.edro08.vistra.domain.sort

/**
 * Filters OS/system junk from both filesystem traversal and .cbz archive entries,
 * while preserving user dot-folders (e.g., `.Extras/`) and `.nomedia` directories.
 */
object JunkFilter {

    private val supportedImageExtensions = setOf(
        "jpg", "jpeg", "png", "webp", "gif", "avif",
    )

    private val supportedVideoExtensions = setOf(
        "mp4", "webm", "mov", "mkv",
    )

    private const val CBZ_EXTENSION = "cbz"

    private val excludedPathSegments = setOf(
        ".thumbnails",
        "__macosx",
    )

    private val excludedExactFileNames = setOf(
        ".ds_store",
        "thumbs.db",
        "desktop.ini",
    )

    private val excludedFilePrefixes = listOf(
        "._",
        ".trashed-",
        ".pending-",
    )

    fun isSupportedImageExtension(fileNameOrPath: String): Boolean {
        val ext = extractExtension(fileNameOrPath) ?: return false
        return ext in supportedImageExtensions
    }

    fun isSupportedVideoExtension(fileNameOrPath: String): Boolean {
        val ext = extractExtension(fileNameOrPath) ?: return false
        return ext in supportedVideoExtensions
    }

    fun isCbzFile(fileNameOrPath: String): Boolean {
        val ext = extractExtension(fileNameOrPath) ?: return false
        return ext == CBZ_EXTENSION
    }

    fun isJunkDirectoryName(dirName: String): Boolean {
        val lower = dirName.lowercase()
        return lower in excludedPathSegments
    }

    fun isJunkFileName(fileName: String): Boolean {
        val lower = fileName.lowercase()
        if (lower in excludedExactFileNames) return true
        return excludedFilePrefixes.any { prefix -> lower.startsWith(prefix) }
    }

    /**
     * Validates a relative entry path inside a `.cbz` archive:
     * rejects directory entries, junk path segments, junk filenames, and non-image files.
     */
    fun isValidCbzImageEntry(entryName: String): Boolean {
        if (entryName.isBlank() || entryName.endsWith('/')) return false
        val normalized = entryName.replace('\\', '/')
        val segments = normalized.split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty()) return false

        for (i in 0 until segments.lastIndex) {
            if (isJunkDirectoryName(segments[i])) return false
        }

        val fileName = segments.last()
        if (isJunkFileName(fileName)) return false
        return isSupportedImageExtension(fileName)
    }

    /**
     * Validates a filesystem image file name (assuming parent directories were already
     * checked with [isJunkDirectoryName]).
     */
    fun isValidImageFileName(fileName: String): Boolean {
        if (isJunkFileName(fileName)) return false
        return isSupportedImageExtension(fileName)
    }

    /**
     * Validates a filesystem video file name (filesystem only; `.cbz` remains strictly image-only).
     */
    fun isValidVideoFileName(fileName: String): Boolean {
        if (isJunkFileName(fileName)) return false
        return isSupportedVideoExtension(fileName)
    }

    /**
     * Validates a filesystem loose media file name (images + optional videos).
     */
    fun isValidMediaFileName(fileName: String, includeVideos: Boolean): Boolean {
        if (isJunkFileName(fileName)) return false
        return isSupportedImageExtension(fileName) || (includeVideos && isSupportedVideoExtension(fileName))
    }

    /**
     * Validates a filesystem `.cbz` archive file name.
     */
    fun isValidCbzFileName(fileName: String): Boolean {
        if (isJunkFileName(fileName)) return false
        return isCbzFile(fileName)
    }

    fun extractExtension(name: String): String? {
        val lastSlash = maxOf(name.lastIndexOf('/'), name.lastIndexOf('\\'))
        val base = if (lastSlash >= 0) name.substring(lastSlash + 1) else name
        val dot = base.lastIndexOf('.')
        if (dot <= 0 || dot == base.lastIndex) return null
        return base.substring(dot + 1).lowercase()
    }
}
