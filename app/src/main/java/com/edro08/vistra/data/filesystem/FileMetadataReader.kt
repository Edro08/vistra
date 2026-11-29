package com.edro08.vistra.data.filesystem

import android.graphics.BitmapFactory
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
}
