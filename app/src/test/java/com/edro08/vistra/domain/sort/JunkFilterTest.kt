package com.edro08.vistra.domain.sort

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JunkFilterTest {

    @Test
    fun excludesSystemJunkFilesAndPrefixes() {
        val junkNames = listOf(
            ".DS_Store",
            ".ds_store",
            "Thumbs.db",
            "desktop.ini",
            "._cover.jpg",
            ".trashed-1700000-photo.jpg",
            ".pending-12345.png",
        )
        junkNames.forEach { name ->
            assertTrue("Expected junk file: $name", JunkFilter.isJunkFileName(name))
            assertFalse("Should not be valid image: $name", JunkFilter.isValidImageFileName(name))
        }
    }

    @Test
    fun excludesJunkDirectoriesButAllowsDotFolders() {
        assertTrue(JunkFilter.isJunkDirectoryName(".thumbnails"))
        assertTrue(JunkFilter.isJunkDirectoryName("__MACOSX"))
        assertTrue(JunkFilter.isJunkDirectoryName("__macosx"))

        assertFalse(JunkFilter.isJunkDirectoryName(".Extras"))
        assertFalse(JunkFilter.isJunkDirectoryName(".hidden_art"))
        assertFalse(JunkFilter.isJunkDirectoryName("Manga"))
    }

    @Test
    fun validatesSupportedImageExtensions() {
        listOf("1.jpg", "2.JPEG", "3.png", "4.webp", "5.gif", "6.avif").forEach { name ->
            assertTrue("Expected valid image: $name", JunkFilter.isValidImageFileName(name))
        }
        listOf(".nomedia", "notes.txt", "ComicInfo.xml", "video.mp4").forEach { name ->
            assertFalse("Expected non-image: $name", JunkFilter.isValidImageFileName(name))
        }
    }

    @Test
    fun validatesCbzEntriesAgainstJunkSegmentsAndFiles() {
        assertFalse(JunkFilter.isValidCbzImageEntry("__MACOSX/._1.jpg"))
        assertFalse(JunkFilter.isValidCbzImageEntry("ch1/.thumbnails/1.jpg"))
        assertFalse(JunkFilter.isValidCbzImageEntry("ch1/.DS_Store"))
        assertFalse(JunkFilter.isValidCbzImageEntry("ch1/"))
        assertFalse(JunkFilter.isValidCbzImageEntry("ComicInfo.xml"))

        assertTrue(JunkFilter.isValidCbzImageEntry("ch1/001.jpg"))
        assertTrue(JunkFilter.isValidCbzImageEntry(".Extras/bonus.avif"))
    }
}
