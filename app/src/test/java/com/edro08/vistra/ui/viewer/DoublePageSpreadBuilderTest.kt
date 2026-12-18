package com.edro08.vistra.ui.viewer

import com.edro08.vistra.domain.model.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DoublePageSpreadBuilderTest {

    private fun img(n: Int) = MediaItem.ImageFile("/p/$n.jpg", "$n.jpg", 100L, n.toLong())
    private fun vid(n: Int) = MediaItem.VideoFile("/p/$n.mp4", "$n.mp4", 500L, n.toLong())

    @Test
    fun returnsEmptyForEmptyInput() {
        assertEquals(emptyList<DoublePageSpread>(), buildDoublePageSpreads(emptyList()))
        assertEquals(0, findSpreadIndexForItem(emptyList(), 0))
    }

    @Test
    fun keepsVideosAsSoloFullWidthSpreadsWhilePairingSurroundingImages() {
        val items: List<MediaItem> = listOf(img(1), img(2), vid(3), img(4), img(5))
        val spreads = buildDoublePageSpreads(items)

        assertEquals(3, spreads.size)
        val first = spreads[0] as DoublePageSpread.ImagePair
        assertEquals(0, first.firstIndex)
        assertEquals(1, first.secondIndex)

        val second = spreads[1] as DoublePageSpread.SoloVideo
        assertEquals(2, second.firstIndex)
        assertEquals(2, second.lastIndex)
        assertEquals("3.mp4", second.video.name)

        val third = spreads[2] as DoublePageSpread.ImagePair
        assertEquals(3, third.firstIndex)
        assertEquals(4, third.secondIndex)

        assertEquals(0, findSpreadIndexForItem(spreads, 0))
        assertEquals(0, findSpreadIndexForItem(spreads, 1))
        assertEquals(1, findSpreadIndexForItem(spreads, 2))
        assertEquals(2, findSpreadIndexForItem(spreads, 3))
        assertEquals(2, findSpreadIndexForItem(spreads, 4))
    }

    @Test
    fun leavesOddImageBeforeVideoUnpairedAndHandlesConsecutiveVideos() {
        val items: List<MediaItem> = listOf(img(1), vid(2), vid(3), img(4))
        val spreads = buildDoublePageSpreads(items)

        assertEquals(4, spreads.size)
        val s0 = spreads[0] as DoublePageSpread.ImagePair
        assertEquals(0, s0.firstIndex)
        assertNull(s0.second)

        assertTrue(spreads[1] is DoublePageSpread.SoloVideo)
        assertTrue(spreads[2] is DoublePageSpread.SoloVideo)

        val s3 = spreads[3] as DoublePageSpread.ImagePair
        assertEquals(3, s3.firstIndex)
        assertNull(s3.second)
    }
}
