package com.edro08.vistra.data.cbz

import com.edro08.vistra.domain.model.CbzPageEntry
import com.edro08.vistra.domain.repository.CbzReader
import com.edro08.vistra.domain.sort.JunkFilter
import com.edro08.vistra.domain.sort.NaturalSortComparator
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.util.zip.ZipFile

/**
 * Random-access `.cbz` reader backed by `java.util.zip.ZipFile` (Central Directory lookup).
 * Never bulk-extracts archives to disk; caches sorted entry metadata in an LRU cache.
 */
class ZipFileCbzReader(
    private val cacheDir: File,
    maxCachedArchives: Int = 64,
) : CbzReader {

    private data class CachedIndex(
        val lastModified: Long,
        val entries: List<CbzPageEntry>,
    )

    private val entryCache = object : LinkedHashMap<String, CachedIndex>(maxCachedArchives, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedIndex>?): Boolean =
            size > maxCachedArchives
    }

    override fun getCoverAndCount(cbzFile: File): Pair<String?, Int> {
        val pages = getPages(cbzFile)
        return pages.firstOrNull()?.entryName to pages.size
    }

    override fun getPages(cbzFile: File): List<CbzPageEntry> {
        if (!cbzFile.isFile || !cbzFile.canRead()) return emptyList()
        val key = cbzFile.absolutePath
        val lastMod = cbzFile.lastModified()

        synchronized(entryCache) {
            val cached = entryCache.get(key)
            if (cached != null && cached.lastModified == lastMod) {
                return cached.entries
            }
        }

        val parsed = readCentralDirectory(cbzFile)
        synchronized(entryCache) {
            entryCache.put(key, CachedIndex(lastMod, parsed))
        }
        return parsed
    }

    override fun openPageStream(cbzFile: File, entryName: String): InputStream? {
        if (!cbzFile.isFile || !cbzFile.canRead()) return null
        val zipFile = runCatching { ZipFile(cbzFile, ZipFile.OPEN_READ) }.getOrNull() ?: return null
        return try {
            val entry = zipFile.getEntry(entryName)
            if (entry == null || entry.isDirectory) {
                zipFile.close()
                null
            } else {
                val rawStream = zipFile.getInputStream(entry)
                object : FilterInputStream(rawStream) {
                    override fun close() {
                        try {
                            super.close()
                        } finally {
                            zipFile.close()
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            runCatching { zipFile.close() }
            null
        }
    }

    override fun stagePageForShare(cbzFile: File, entryName: String): File? {
        val stagingDir = File(cacheDir, SHARE_STAGING_DIR).apply { mkdirs() }
        // Clean previous staged files so cache stays bounded
        stagingDir.listFiles()?.forEach { old ->
            runCatching { old.delete() }
        }
        val rawName = entryName.substringAfterLast('/').substringAfterLast('\\')
        val safeName = rawName.ifBlank { "pagina.jpg" }.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(stagingDir, safeName)

        return openPageStream(cbzFile, entryName)?.use { input ->
            target.outputStream().use { output ->
                input.copyTo(output)
            }
            target
        }
    }

    override fun clearMemoryCache() {
        synchronized(entryCache) {
            entryCache.clear()
        }
    }

    private fun readCentralDirectory(cbzFile: File): List<CbzPageEntry> {
        return runCatching {
            ZipFile(cbzFile, ZipFile.OPEN_READ).use { zip ->
                val rawEntries = mutableListOf<CbzPageEntry>()
                val enumeration = zip.entries()
                while (enumeration.hasMoreElements()) {
                    val entry = enumeration.nextElement()
                    val name = entry.name
                    if (!entry.isDirectory && JunkFilter.isValidCbzImageEntry(name)) {
                        val displayName = name.substringAfterLast('/').substringAfterLast('\\')
                        rawEntries.add(
                            CbzPageEntry(
                                entryName = name,
                                displayName = displayName,
                                pageIndex = 0,
                                compressedSize = entry.compressedSize.coerceAtLeast(0L),
                                uncompressedSize = entry.size.coerceAtLeast(0L),
                            ),
                        )
                    }
                }
                rawEntries.sortWith { a, b ->
                    NaturalSortComparator.compare(a.entryName, b.entryName)
                }
                rawEntries.mapIndexed { index, entry ->
                    entry.copy(pageIndex = index)
                }
            }
        }.getOrElse { emptyList() }
    }

    companion object {
        const val SHARE_STAGING_DIR = "share_staging"
    }
}
