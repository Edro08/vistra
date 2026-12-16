package com.edro08.vistra.data.filesystem

import com.edro08.vistra.domain.model.CbzPageEntry
import com.edro08.vistra.domain.model.CollectionType
import com.edro08.vistra.domain.model.CoverSource
import com.edro08.vistra.domain.repository.CbzReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class IncrementalScannerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun scansDotFoldersAndNomediaWhileExcludingOsJunk() {
        val root = tempFolder.newFolder("LibraryRoot")
        File(root, "1.jpg").writeBytes(byteArrayOf(1, 2, 3))
        File(root, ".DS_Store").writeText("junk")
        File(root, ".trashed-999.jpg").writeBytes(byteArrayOf(9))

        val extrasDir = File(root, ".Extras").apply { mkdirs() }
        File(extrasDir, "2.png").writeBytes(byteArrayOf(4, 5))
        File(extrasDir, "10.png").writeBytes(byteArrayOf(6, 7))

        val nomediaDir = File(root, "Private").apply { mkdirs() }
        File(nomediaDir, ".nomedia").writeText("")
        File(nomediaDir, "cover.webp").writeBytes(byteArrayOf(8))

        val junkDir = File(root, ".thumbnails").apply { mkdirs() }
        File(junkDir, "thumb.jpg").writeBytes(byteArrayOf(10))

        val cbzFile = File(root, "vol1.cbz")
        createSampleZip(cbzFile, listOf("2.jpg", "10.jpg", "1.jpg", "__MACOSX/._1.jpg"))

        var cbzInspectCount = 0
        val fakeCbzReader = object : CbzReader {
            override fun getCoverAndCount(cbzFile: File): Pair<String?, Int> {
                cbzInspectCount++
                return "1.jpg" to 3
            }

            override fun getPages(cbzFile: File): List<CbzPageEntry> = emptyList()
            override fun openPageStream(cbzFile: File, entryName: String): InputStream? = null
            override fun stagePageForShare(cbzFile: File, entryName: String): File? = null
            override fun clearMemoryCache() {}
        }

        val scanner = IncrementalScanner(fakeCbzReader)
        val firstScan = scanner.scanRoot(root, emptyMap())

        val byName = firstScan.collections.associateBy { it.name }
        assertNull(byName[".thumbnails"])

        val extras = byName[".Extras"]
        assertNotNull(extras)
        assertTrue(extras!!.isHiddenDot)
        assertEquals(2, extras.itemCount)

        val nomedia = byName["Private"]
        assertNotNull(nomedia)
        assertTrue(nomedia!!.hasNomedia)
        assertEquals(1, nomedia.itemCount)

        val cbz = byName["vol1.cbz"]
        assertNotNull(cbz)
        assertEquals(CollectionType.CBZ, cbz!!.type)
        assertEquals(3, cbz.itemCount)
        assertEquals(1, cbzInspectCount)

        // Second incremental scan with unchanged lastModified skips re-inspecting .cbz
        val existing = firstScan.collections.associateBy { it.path }
        scanner.scanRoot(root, existing, forceFullScan = false)
        assertEquals(1, cbzInspectCount)
    }

    @Test
    fun scansVideosAndVideoOnlyFoldersAndRespectsIncludeVideosFlag() {
        val root = tempFolder.newFolder("VideoRoot")

        val mixedDir = File(root, "Mixed").apply { mkdirs() }
        File(mixedDir, "1.mp4").writeBytes(byteArrayOf(1, 2))
        File(mixedDir, "2.jpg").writeBytes(byteArrayOf(3, 4))
        File(mixedDir, ".trashed-3.mkv").writeBytes(byteArrayOf(5))

        val videoOnlyDir = File(root, "ClipsOnly").apply { mkdirs() }
        File(videoOnlyDir, "clip1.webm").writeBytes(byteArrayOf(1))
        File(videoOnlyDir, "clip2.mov").writeBytes(byteArrayOf(2))
        File(videoOnlyDir, "clip3.mkv").writeBytes(byteArrayOf(3))

        val hiddenVideoDir = File(root, ".Extras").apply { mkdirs() }
        File(hiddenVideoDir, ".nomedia").writeText("")
        File(hiddenVideoDir, "secret.mp4").writeBytes(byteArrayOf(9))

        val noopCbzReader = object : CbzReader {
            override fun getCoverAndCount(cbzFile: File): Pair<String?, Int> = null to 0
            override fun getPages(cbzFile: File): List<CbzPageEntry> = emptyList()
            override fun openPageStream(cbzFile: File, entryName: String): InputStream? = null
            override fun stagePageForShare(cbzFile: File, entryName: String): File? = null
            override fun clearMemoryCache() {}
        }

        val scanner = IncrementalScanner(noopCbzReader)

        // With includeVideos = true (default)
        val withVideos = scanner.scanRoot(root, emptyMap(), includeHidden = true, includeVideos = true)
            .collections.associateBy { it.name }

        val mixed = withVideos["Mixed"]
        assertNotNull(mixed)
        assertEquals(2, mixed!!.itemCount)
        assertEquals(2, mixed.directImageCount)
        assertTrue("Expected VideoCover when 1.mp4 sorts first", mixed.cover is CoverSource.VideoCover)

        val clipsOnly = withVideos["ClipsOnly"]
        assertNotNull(clipsOnly)
        assertEquals(3, clipsOnly!!.itemCount)
        assertTrue(clipsOnly.cover is CoverSource.VideoCover)

        val hidden = withVideos[".Extras"]
        assertNotNull(hidden)
        assertTrue(hidden!!.isHiddenDot)
        assertTrue(hidden.hasNomedia)
        assertEquals(1, hidden.itemCount)
        assertTrue(hidden.cover is CoverSource.VideoCover)

        // With includeVideos = false (pure image mode, AC-17)
        val withoutVideos = scanner.scanRoot(root, emptyMap(), includeHidden = true, includeVideos = false)
            .collections.associateBy { it.name }

        val mixedImagesOnly = withoutVideos["Mixed"]
        assertNotNull(mixedImagesOnly)
        assertEquals(1, mixedImagesOnly!!.itemCount)
        assertTrue(mixedImagesOnly.cover is CoverSource.FileCover)
        assertNull("Video-only folder should disappear when showVideos=false", withoutVideos["ClipsOnly"])
        assertNull("Hidden video-only folder should disappear when showVideos=false", withoutVideos[".Extras"])
    }

    private fun createSampleZip(file: File, entries: List<String>) {
        ZipOutputStream(file.outputStream()).use { zos ->
            entries.forEach { name ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(byteArrayOf(1, 2, 3))
                zos.closeEntry()
            }
        }
    }
}
