package com.edro08.vistra.data.image

import android.content.Context
import android.os.StatFs
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.gif.AnimatedImageDecoder
import coil3.memory.MemoryCache
import coil3.request.crossfade
import com.edro08.vistra.domain.model.AppSettings
import com.edro08.vistra.domain.repository.CbzReader
import com.edro08.vistra.domain.repository.VideoMetadataProvider
import kotlinx.coroutines.Dispatchers
import okio.Path.Companion.toOkioPath
import java.io.File
import kotlin.math.min

object VistraImageLoaderFactory {

    const val IMAGE_CACHE_DIR = "image_cache"

    fun create(
        context: Context,
        cbzReader: CbzReader,
        videoMetadataProvider: VideoMetadataProvider? = null,
        configuredCapBytes: Long = AppSettings.DEFAULT_CACHE_CAP_BYTES,
    ): ImageLoader {
        val cacheDir = File(context.cacheDir, IMAGE_CACHE_DIR).apply { mkdirs() }
        val boundedMaxBytes = computeBoundedCacheBytes(cacheDir, configuredCapBytes)

        return ImageLoader.Builder(context)
            .fetcherCoroutineContext(Dispatchers.IO.limitedParallelism(4))
            .decoderCoroutineContext(Dispatchers.Default.limitedParallelism(3))
            .components {
                add(CbzPageKeyer())
                add(CbzPageFetcher.Factory(cbzReader))
                add(LooseThumbnailKeyer())
                add(LooseThumbnailFetcher.Factory())
                add(VideoThumbnailKeyer())
                add(VideoThumbnailFetcher.Factory(videoMetadataProvider))
                add(AnimatedImageDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.toOkioPath())
                    .maxSizeBytes(boundedMaxBytes)
                    .build()
            }
            .crossfade(true)
            .build()
    }

    fun computeBoundedCacheBytes(cacheDir: File, configuredCapBytes: Long): Long {
        val availableBytes = runCatching {
            val stat = StatFs(cacheDir.absolutePath)
            stat.availableBytes
        }.getOrDefault(configuredCapBytes)
        val tenPercentFree = (availableBytes * 0.10).toLong().coerceAtLeast(16L * 1024L * 1024L)
        return min(configuredCapBytes.coerceAtLeast(16L * 1024L * 1024L), tenPercentFree)
    }
}
