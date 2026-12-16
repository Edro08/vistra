package com.edro08.vistra.data.filesystem

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import com.edro08.vistra.domain.model.MediaItem
import com.edro08.vistra.domain.model.MediaMetadata
import com.edro08.vistra.domain.repository.CbzReader
import com.edro08.vistra.domain.sort.JunkFilter
import java.io.File

object FileMetadataReader {

    fun readMetadata(
        item: MediaItem,
        cbzReader: CbzReader,
        totalPages: Int? = null,
    ): MediaMetadata {
        return when (item) {
            is MediaItem.ImageFile -> {
                val bounds = readImageBounds(File(item.path))
                val format = (JunkFilter.extractExtension(item.name) ?: "img").uppercase()
                MediaMetadata(
                    name = item.name,
                    path = item.path,
                    format = format,
                    sizeBytes = item.sizeBytes,
                    widthPx = bounds?.first,
                    heightPx = bounds?.second,
                    pageCount = null,
                    currentPage = null,
                    durationMs = null,
                    isVideo = false,
                )
            }

            is MediaItem.VideoFile -> {
                val videoInfo = readVideoInfo(File(item.path))
                val format = (JunkFilter.extractExtension(item.name) ?: "video").uppercase()
                MediaMetadata(
                    name = item.name,
                    path = item.path,
                    format = format,
                    sizeBytes = item.sizeBytes,
                    widthPx = videoInfo?.widthPx,
                    heightPx = videoInfo?.heightPx,
                    pageCount = null,
                    currentPage = null,
                    durationMs = videoInfo?.durationMs ?: item.durationMs,
                    isVideo = true,
                )
            }

            is MediaItem.CbzPage -> {
                val cbzFile = File(item.cbzPath)
                val bounds = cbzReader.openPageStream(cbzFile, item.entryName)?.use { stream ->
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeStream(stream, null, opts)
                    if (opts.outWidth > 0 && opts.outHeight > 0) {
                        opts.outWidth to opts.outHeight
                    } else {
                        null
                    }
                }
                val format = (JunkFilter.extractExtension(item.entryName) ?: "cbz").uppercase()
                MediaMetadata(
                    name = item.name,
                    path = "${item.cbzPath}#${item.entryName}",
                    format = "CBZ · $format",
                    sizeBytes = item.sizeBytes,
                    widthPx = bounds?.first,
                    heightPx = bounds?.second,
                    pageCount = totalPages,
                    currentPage = item.pageIndex + 1,
                    durationMs = null,
                    isVideo = false,
                )
            }
        }
    }

    private fun readImageBounds(file: File): Pair<Int, Int>? {
        if (!file.isFile || !file.canRead()) return null
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            if (opts.outWidth > 0 && opts.outHeight > 0) {
                opts.outWidth to opts.outHeight
            } else {
                null
            }
        }.getOrNull()
    }

    private data class VideoInfo(
        val widthPx: Int?,
        val heightPx: Int?,
        val durationMs: Long?,
    )

    private fun readVideoInfo(file: File): VideoInfo? {
        if (!file.isFile || !file.canRead()) return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val (w, h) = if (rawW != null && rawH != null && (rotation == 90 || rotation == 270)) {
                rawH to rawW
            } else {
                rawW to rawH
            }
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
            VideoInfo(widthPx = w, heightPx = h, durationMs = durationMs)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
