package com.edro08.vistra.data.image

import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import com.edro08.vistra.domain.model.CbzPageKey
import com.edro08.vistra.domain.repository.CbzReader
import com.edro08.vistra.domain.sort.JunkFilter
import okio.FileSystem
import okio.buffer
import okio.sink
import okio.source
import java.io.File

class CbzPageKeyer : Keyer<CbzPageKey> {
    override fun key(data: CbzPageKey, options: Options): String = data.cacheKey()
}

class CbzPageFetcher(
    private val data: CbzPageKey,
    private val cbzReader: CbzReader,
    private val diskCache: DiskCache?,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val cacheKey = data.cacheKey()
        val mimeType = when (JunkFilter.extractExtension(data.entryName)) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "avif" -> "image/avif"
            else -> null
        }

        // Serve from Coil DiskCache when already extracted
        diskCache?.openSnapshot(cacheKey)?.let { snapshot ->
            return SourceFetchResult(
                source = ImageSource(
                    file = snapshot.data,
                    fileSystem = FileSystem.SYSTEM,
                    diskCacheKey = cacheKey,
                    closeable = snapshot,
                ),
                mimeType = mimeType,
                dataSource = DataSource.DISK,
            )
        }

        val stream = cbzReader.openPageStream(File(data.cbzPath), data.entryName) ?: return null

        // Persist extracted page/cover into Coil DiskCache for fast future loads
        val editor = diskCache?.openEditor(cacheKey)
        if (editor != null) {
            try {
                stream.use { input ->
                    FileSystem.SYSTEM.sink(editor.data).buffer().use { out ->
                        out.writeAll(input.source())
                    }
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
                        mimeType = mimeType,
                        dataSource = DataSource.DISK,
                    )
                }
            } catch (t: Throwable) {
                runCatching { editor.abort() }
                throw t
            }
        }

        return SourceFetchResult(
            source = ImageSource(
                source = stream.source().buffer(),
                fileSystem = FileSystem.SYSTEM,
            ),
            mimeType = mimeType,
            dataSource = DataSource.DISK,
        )
    }

    class Factory(
        private val cbzReader: CbzReader,
    ) : Fetcher.Factory<CbzPageKey> {
        override fun create(
            data: CbzPageKey,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher = CbzPageFetcher(data, cbzReader, imageLoader.diskCache)
    }
}
