package com.edro08.vistra.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoDurationFormatterTest {

    @Test
    fun formatsSecondsMinutesAndHoursCleanly() {
        assertEquals("0:00", formatVideoDuration(-500L))
        assertEquals("0:00", formatVideoDuration(0L))
        assertEquals("0:04", formatVideoDuration(4_000L))
        assertEquals("0:18", formatVideoDuration(18_500L))
        assertEquals("1:24", formatVideoDuration(84_000L))
        assertEquals("12:05", formatVideoDuration(725_000L))
        assertEquals("1:05:22", formatVideoDuration(3_922_000L))
    }
}
