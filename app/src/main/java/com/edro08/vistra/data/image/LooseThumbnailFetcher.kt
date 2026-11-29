package com.edro08.vistra.data.image

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import com.edro08.vistra.domain.model.LooseThumbnailKey
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import okio.buffer
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

class LooseThumbnailKeyer : Keyer<LooseThumbnailKey> {
    override fun key(data: LooseThumbnailKey, options: Options): String = data.cacheKey()
}

/**
 * Generates and caches compact (<=512px WebP) thumbnails in Coil's DiskCache
 * for heavy loose image files (>=256 KB), while streaming smaller files directly.
 */
class LooseThumbnailFetcher(
    private val data: LooseThumbnailKey,
    private val diskCache: DiskCache?,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val file = File(data.filePath)
        if (!file.exists() || !file.isFile || !file.canRead()) return null

        val mimeType = when (file.extension.lowercase()) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "avif" -> "image/avif"
            else -> "image/jpeg"
        }

        // Small files & animated GIFs stream directly without duplicating on disk
        if (file.length() < MIN_CACHEABLE_BYTES || mimeType == "image/gif") {
            return SourceFetchResult(
                source = ImageSource(
                    file = file.toOkioPath(),
                    fileSystem = FileSystem.SYSTEM,
                ),
                mimeType = mimeType,
                dataSource = DataSource.DISK,
            )
        }

        val cacheKey = data.cacheKey()
        diskCache?.openSnapshot(cacheKey)?.let { snapshot ->
            return SourceFetchResult(
                source = ImageSource(
                    file = snapshot.data,
                    fileSystem = FileSystem.SYSTEM,
                    diskCacheKey = cacheKey,
                    closeable = snapshot,
                ),
                mimeType = "image/webp",
                dataSource = DataSource.DISK,
            )
        }

        val editor = diskCache?.openEditor(cacheKey)
        if (editor != null) {
            try {
                val source = ImageDecoder.createSource(file)
                val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val w = info.size.width
                    val h = info.size.height
                    val longest = max(w, h)
                    if (longest > MAX_THUMB_PX) {
                        val ratio = MAX_THUMB_PX.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * ratio).roundToInt().coerceAtLeast(1),
                            (h * ratio).roundToInt().coerceAtLeast(1),
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                try {
                    FileSystem.SYSTEM.sink(editor.data).buffer().outputStream().use { out ->
                        bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 82, out)
                    }
                } finally {
                    bitmap.recycle()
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
                        mimeType = "image/webp",
                        dataSource = DataSource.DISK,
                    )
                }
            } catch (t: Throwable) {
                runCatching { editor.abort() }
                // Fall back to direct file read if decoding/compression fails
            }
        }

        return SourceFetchResult(
            source = ImageSource(
                file = file.toOkioPath(),
                fileSystem = FileSystem.SYSTEM,
            ),
            mimeType = mimeType,
            dataSource = DataSource.DISK,
        )
    }

    class Factory : Fetcher.Factory<LooseThumbnailKey> {
        override fun create(
            data: LooseThumbnailKey,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher = LooseThumbnailFetcher(data, imageLoader.diskCache)
    }

    companion object {
        private const val MIN_CACHEABLE_BYTES = 256L * 1024L
        private const val MAX_THUMB_PX = 512
    }
}
