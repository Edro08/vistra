package com.edro08.vistra.data.filesystem

import android.media.MediaMetadataRetriever
import android.util.LruCache
import com.edro08.vistra.data.db.VideoMetadataCacheDao
import com.edro08.vistra.data.db.VideoMetadataCacheEntity
import com.edro08.vistra.domain.repository.VideoMetadataProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Layered video duration/metadata cache:
 * RAM LruCache -> SQLite `video_metadata_cache` -> bounded `MediaMetadataRetriever` probe on IO.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class VideoDurationCache(
    private val dao: VideoMetadataCacheDao,
) : VideoMetadataProvider {

    private val probeDispatcher = Dispatchers.IO.limitedParallelism(2)
    private val memoryCache = LruCache<String, Long>(512)

    private fun cacheKey(filePath: String, lastModified: Long): String = "$filePath::$lastModified"

    override fun peekDurationMs(filePath: String, lastModified: Long): Long? {
        return memoryCache.get(cacheKey(filePath, lastModified))
    }

    override suspend fun getDurationMs(filePath: String, lastModified: Long): Long? {
        val key = cacheKey(filePath, lastModified)
        memoryCache.get(key)?.let { return it }

        val dbHit = dao.getByPath(filePath)
        if (dbHit != null && dbHit.lastModified == lastModified && dbHit.durationMs >= 0L) {
            memoryCache.put(key, dbHit.durationMs)
            return dbHit.durationMs
        }

        return withContext(probeDispatcher) {
            val file = File(filePath)
            if (!file.isFile || !file.canRead()) return@withContext null
            val probed = probeVideoMetadata(file) ?: return@withContext null
            memoryCache.put(key, probed.durationMs)
            dao.upsert(
                VideoMetadataCacheEntity(
                    path = filePath,
                    lastModified = lastModified,
                    durationMs = probed.durationMs,
                    widthPx = probed.widthPx,
                    heightPx = probed.heightPx,
                ),
            )
            probed.durationMs
        }
    }

    override suspend fun putMetadata(
        filePath: String,
        lastModified: Long,
        durationMs: Long,
        widthPx: Int?,
        heightPx: Int?,
    ) {
        if (durationMs < 0L) return
        memoryCache.put(cacheKey(filePath, lastModified), durationMs)
        dao.upsert(
            VideoMetadataCacheEntity(
                path = filePath,
                lastModified = lastModified,
                durationMs = durationMs,
                widthPx = widthPx,
                heightPx = heightPx,
            ),
        )
    }

    override fun clearMemoryCache() {
        memoryCache.evictAll()
    }

    private data class ProbedMeta(
        val durationMs: Long,
        val widthPx: Int?,
        val heightPx: Int?,
    )

    private fun probeVideoMetadata(file: File): ProbedMeta? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: return null
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val (w, h) = if (rawW != null && rawH != null && (rotation == 90 || rotation == 270)) {
                rawH to rawW
            } else {
                rawW to rawH
            }
            ProbedMeta(durationMs = durationMs, widthPx = w, heightPx = h)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
