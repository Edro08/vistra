package com.edro08.vistra.data.cbz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipFileCbzReaderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun readsCoverAndPagesInNaturalOrderIgnoringOsJunkWithoutExtractingArchive() {
        val cacheDir = tempFolder.newFolder("cache")
        val cbzFile = tempFolder.newFile("manga.cbz")

        ZipOutputStream(cbzFile.outputStream()).use { zos ->
            val entries = listOf(
                "__MACOSX/._1.jpg" to byteArrayOf(0),
                ".thumbnails/thumb.jpg" to byteArrayOf(0),
                ".DS_Store" to byteArrayOf(0),
                "ComicInfo.xml" to "<ComicInfo/>".toByteArray(),
                "0.mp4" to byteArrayOf(9, 9),
                "clip.webm" to byteArrayOf(8, 8),
                "10.jpg" to byteArrayOf(10, 10),
                "2.jpg" to byteArrayOf(2, 2),
                "1.jpg" to byteArrayOf(1, 1),
            )
            entries.forEach { (name, bytes) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }

        val reader = ZipFileCbzReader(cacheDir = cacheDir)
        val (cover, count) = reader.getCoverAndCount(cbzFile)
        assertEquals("1.jpg", cover)
        assertEquals(3, count)

        val pages = reader.getPages(cbzFile)
        assertEquals(listOf("1.jpg", "2.jpg", "10.jpg"), pages.map { it.entryName })
        assertEquals(listOf(0, 1, 2), pages.map { it.pageIndex })

        // Single-page streaming returns exact bytes without extracting other pages
        val page10Bytes = reader.openPageStream(cbzFile, "10.jpg")?.use { it.readBytes() }
        assertNotNull(page10Bytes)
        assertEquals(listOf<Byte>(10, 10), page10Bytes!!.toList())
        assertNull(reader.openPageStream(cbzFile, "missing.jpg"))

        // Cache dir remains empty until share staging is requested
        assertEquals(0, cacheDir.listFiles()?.size ?: 0)

        val staged = reader.stagePageForShare(cbzFile, "2.jpg")
        assertNotNull(staged)
        assertEquals(listOf<Byte>(2, 2), staged!!.readBytes().toList())
    }
}
