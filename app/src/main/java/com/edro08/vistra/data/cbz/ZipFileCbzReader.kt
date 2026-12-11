package com.edro08.vistra.data.cbz

import com.edro08.vistra.domain.model.CbzPageEntry
import com.edro08.vistra.domain.repository.CbzReader
import com.edro08.vistra.domain.sort.JunkFilter
import com.edro08.vistra.domain.sort.NaturalSortComparator
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipFile

/**
 * Random-access `.cbz` reader backed by `java.util.zip.ZipFile` (Central Directory lookup).
 * Never bulk-extracts archives to disk; caches sorted entry metadata and keeps a small
 * reference-counted LRU pool of open `ZipFile` handles to avoid re-reading central directories.
 */
class ZipFileCbzReader(
    private val cacheDir: File,
    maxCachedArchives: Int = 64,
    private val maxOpenZips: Int = 3,
) : CbzReader {

    private data class CachedIndex(
        val lastModified: Long,
        val entries: List<CbzPageEntry>,
    )

    private class PooledZip(
        val lastModified: Long,
        val zipFile: ZipFile,
        var activeRefs: Int = 0,
        var evicted: Boolean = false,
    )

    private val entryCache = object : LinkedHashMap<String, CachedIndex>(maxCachedArchives, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedIndex>?): Boolean =
            size > maxCachedArchives
    }

    private val poolLock = Any()
    private val zipPool = LinkedHashMap<String, PooledZip>(maxOpenZips + 1, 0.75f, true)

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
        val pooled = acquireZip(cbzFile) ?: return null
        return try {
            val entry = pooled.zipFile.getEntry(entryName)
            if (entry == null || entry.isDirectory) {
                releaseZip(pooled)
                null
            } else {
                val rawStream = pooled.zipFile.getInputStream(entry)
                val released = AtomicBoolean(false)
                object : FilterInputStream(rawStream) {
                    override fun close() {
                        try {
                            super.close()
                        } finally {
                            if (released.compareAndSet(false, true)) {
                                releaseZip(pooled)
                            }
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            releaseZip(pooled)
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
        val toClose = mutableListOf<ZipFile>()
        synchronized(poolLock) {
            for (pooled in zipPool.values) {
                pooled.evicted = true
                if (pooled.activeRefs == 0) {
                    toClose.add(pooled.zipFile)
                }
            }
            zipPool.clear()
        }
        toClose.forEach { runCatching { it.close() } }
    }

    private fun acquireZip(cbzFile: File): PooledZip? {
        val key = cbzFile.absolutePath
        val lastMod = cbzFile.lastModified()
        var staleToClose: ZipFile? = null

        synchronized(poolLock) {
            val existing = zipPool[key]
            if (existing != null) {
                if (existing.lastModified == lastMod) {
                    existing.activeRefs++
                    return existing
                } else {
                    zipPool.remove(key)
                    existing.evicted = true
                    if (existing.activeRefs == 0) {
                        staleToClose = existing.zipFile
                    }
                }
            }
        }
        staleToClose?.let { runCatching { it.close() } }

        val opened = runCatching { ZipFile(cbzFile, ZipFile.OPEN_READ) }.getOrNull() ?: return null
        var evictedToClose: ZipFile? = null
        var duplicateToClose: ZipFile? = null

        val result = synchronized(poolLock) {
            val winner = zipPool[key]
            if (winner != null && winner.lastModified == lastMod) {
                duplicateToClose = opened
                winner.activeRefs++
                winner
            } else {
                val pooled = PooledZip(lastModified = lastMod, zipFile = opened, activeRefs = 1)
                zipPool[key] = pooled
                if (zipPool.size > maxOpenZips) {
                    val iterator = zipPool.entries.iterator()
                    if (iterator.hasNext()) {
                        val eldest = iterator.next().value
                        if (eldest !== pooled) {
                            iterator.remove()
                            eldest.evicted = true
                            if (eldest.activeRefs == 0) {
                                evictedToClose = eldest.zipFile
                            }
                        }
                    }
                }
                pooled
            }
        }
        duplicateToClose?.let { runCatching { it.close() } }
        evictedToClose?.let { runCatching { it.close() } }
        return result
    }

    private fun releaseZip(pooled: PooledZip) {
        var toClose: ZipFile? = null
        synchronized(poolLock) {
            pooled.activeRefs = (pooled.activeRefs - 1).coerceAtLeast(0)
            if (pooled.evicted && pooled.activeRefs == 0) {
                toClose = pooled.zipFile
            }
        }
        toClose?.let { runCatching { it.close() } }
    }

    private fun readCentralDirectory(cbzFile: File): List<CbzPageEntry> {
        val pooled = acquireZip(cbzFile) ?: return emptyList()
        return try {
            val rawEntries = mutableListOf<CbzPageEntry>()
            val enumeration = pooled.zipFile.entries()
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
        } catch (_: Throwable) {
            emptyList()
        } finally {
            releaseZip(pooled)
        }
    }

    companion object {
        const val SHARE_STAGING_DIR = "share_staging"
    }
}
