package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepCoreTest {
    @Test
    fun fullVolumeUntilTheLastMinute() {
        assertEquals(1f, SleepCore.fadeVolume(10 * 60_000L), 0.0001f)
        assertEquals(1f, SleepCore.fadeVolume(SleepCore.FADE_MS), 0.0001f)
    }

    @Test
    fun fadesDownSmoothlyToSilence() {
        var last = 1f
        var ms = SleepCore.FADE_MS - 500
        while (ms > 0) {
            val v = SleepCore.fadeVolume(ms)
            assertTrue("volume must never go up while fading", v <= last)
            assertTrue(v in 0f..1f)
            last = v
            ms -= 500
        }
        assertEquals(0f, SleepCore.fadeVolume(0), 0.0001f)
        assertEquals(0f, SleepCore.fadeVolume(-5), 0.0001f)
        assertEquals(0.25f, SleepCore.fadeVolume(SleepCore.FADE_MS / 2), 0.0001f)
    }

    @Test
    fun aZeroLengthFade_isNoFade() {
        assertEquals(1f, SleepCore.fadeVolume(100, 0), 0.0001f)
    }
}
