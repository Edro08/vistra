package com.edro08.vistra.domain.sort

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NaturalSortComparatorTest {

    @Test
    fun sortsNumericFilenamesNaturally() {
        val input = listOf("10.jpg", "2.jpg", "1.jpg", "20.jpg", "3.jpg")
        val sorted = input.sortedWith(NaturalSortComparator)
        assertEquals(listOf("1.jpg", "2.jpg", "3.jpg", "10.jpg", "20.jpg"), sorted)
    }

    @Test
    fun sortsNestedCbzPathsNaturally() {
        val input = listOf("vol1/10.jpg", "vol1/2.jpg", "vol1/1.jpg", "vol2/1.jpg")
        val sorted = input.sortedWith(NaturalSortComparator)
        assertEquals(listOf("vol1/1.jpg", "vol1/2.jpg", "vol1/10.jpg", "vol2/1.jpg"), sorted)
    }

    @Test
    fun handlesLeadingZerosDeterministically() {
        val input = listOf("002.png", "2.png", "02.png", "10.png")
        val sorted = input.sortedWith(NaturalSortComparator)
        assertEquals(listOf("2.png", "02.png", "002.png", "10.png"), sorted)
    }

    @Test
    fun handlesMixedCaseTextCaseInsensitively() {
        val input = listOf("cap2.jpg", "Cap10.jpg", "cap1.jpg")
        val sorted = input.sortedWith(NaturalSortComparator)
        assertEquals(listOf("cap1.jpg", "cap2.jpg", "Cap10.jpg"), sorted)
    }

    @Test
    fun handlesHugeNumbersWithoutLongOverflow() {
        val a = "page_99999999999999999999999999999.jpg"
        val b = "page_100000000000000000000000000000.jpg"
        assertTrue(NaturalSortComparator.compare(a, b) < 0)
    }

    @Test
    fun sortsMixedImagesAndVideosNaturally() {
        val input = listOf("10.jpg", "2.mp4", "11.webm", "1.jpg")
        val sorted = input.sortedWith(NaturalSortComparator)
        assertEquals(listOf("1.jpg", "2.mp4", "10.jpg", "11.webm"), sorted)
    }
}
