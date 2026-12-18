package com.edro08.vistra.data.image

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import com.edro08.vistra.domain.model.VideoThumbnailKey
import com.edro08.vistra.domain.repository.VideoMetadataProvider
import okio.Buffer
import okio.FileSystem
import okio.buffer
import java.io.File

class VideoThumbnailKeyer : Keyer<VideoThumbnailKey> {
    override fun key(data: VideoThumbnailKey, options: Options): String = data.cacheKey()
}

/**
 * Extracts and caches compact (<=512px JPEG) video frame thumbnails in Coil's shared
 * bounded DiskCache, populating [VideoMetadataProvider] (duration + dimensions) in the
 * same single-pass [MediaMetadataRetriever] call.
 */
class VideoThumbnailFetcher(
    private val data: VideoThumbnailKey,
    private val diskCache: DiskCache?,
    private val videoMetadataProvider: VideoMetadataProvider?,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val file = File(data.filePath)
        if (!file.exists() || !file.isFile || !file.canRead()) return null

        val cacheKey = data.cacheKey()
        diskCache?.openSnapshot(cacheKey)?.let { snapshot ->
            return SourceFetchResult(
                source = ImageSource(
                    file = snapshot.data,
                    fileSystem = FileSystem.SYSTEM,
                    diskCacheKey = cacheKey,
                    closeable = snapshot,
                ),
                mimeType = "image/jpeg",
                dataSource = DataSource.DISK,
            )
        }

        val bitmap = extractFrameAndCacheMetadata(file) ?: return null
        try {
            val editor = diskCache?.openEditor(cacheKey)
            if (editor != null) {
                try {
                    FileSystem.SYSTEM.sink(editor.data).buffer().outputStream().use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    }
                    val snapshot = editor.commitAndOpenSnapshot()
                    if (snapshot != null) {
                        return SourceFetchResult(
                            source = ImageSource(
                                file = snapshot.data,
                                fileSystem = FileSystem.SYSTEM,
                                diskCacheKey = cacheKey,
                                closeable = snapshot,
                            ),
                            mimeType = "image/jpeg",
                            dataSource = DataSource.DISK,
                        )
                    }
                } catch (_: Throwable) {
                    runCatching { editor.abort() }
                }
            }

            // Fallback in-memory JPEG buffer if DiskCache is unavailable
            val buffer = Buffer()
            buffer.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            return SourceFetchResult(
                source = ImageSource(
                    source = buffer,
                    fileSystem = FileSystem.SYSTEM,
                ),
                mimeType = "image/jpeg",
                dataSource = DataSource.DISK,
            )
        } finally {
            bitmap.recycle()
        }
    }

    private suspend fun extractFrameAndCacheMetadata(file: File): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val (w, h) = if (rawW != null && rawH != null && (rotation == 90 || rotation == 270)) {
                rawH to rawW
            } else {
                rawW to rawH
            }

            if (durationMs != null) {
                videoMetadataProvider?.putMetadata(
                    filePath = data.filePath,
                    lastModified = data.lastModified,
                    durationMs = durationMs,
                    widthPx = w,
                    heightPx = h,
                )
            }

            val frameTimeUs = if (durationMs != null && durationMs >= 1_500L) {
                1_000_000L
            } else {
                0L
            }
            retriever.getScaledFrameAtTime(
                frameTimeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                MAX_THUMB_PX,
                MAX_THUMB_PX,
            ) ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    class Factory(
        private val videoMetadataProvider: VideoMetadataProvider? = null,
    ) : Fetcher.Factory<VideoThumbnailKey> {
        override fun create(
            data: VideoThumbnailKey,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher = VideoThumbnailFetcher(
            data = data,
            diskCache = imageLoader.diskCache,
            videoMetadataProvider = videoMetadataProvider,
        )
    }

    companion object {
        private const val MAX_THUMB_PX = 512
    }
}
