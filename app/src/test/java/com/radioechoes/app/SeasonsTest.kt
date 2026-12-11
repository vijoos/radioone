package com.radioechoes.app

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeasonsTest {
    @Test
    fun seasons_followTheCalendar() {
        assertEquals("christmas", Seasons.on(LocalDate.of(2026, 12, 1))!!.key)
        assertEquals("christmas", Seasons.on(LocalDate.of(2026, 12, 25))!!.key)
        assertEquals("christmas", Seasons.on(LocalDate.of(2027, 1, 6))!!.key)
        assertNull(Seasons.on(LocalDate.of(2027, 1, 7)))
        assertNull(Seasons.on(LocalDate.of(2026, 9, 30)))
        assertEquals("halloween", Seasons.on(LocalDate.of(2026, 10, 1))!!.key)
        assertEquals("halloween", Seasons.on(LocalDate.of(2026, 11, 2))!!.key)
        assertNull(Seasons.on(LocalDate.of(2026, 11, 3)))
        assertNull(Seasons.on(LocalDate.of(2026, 7, 4)))
    }

    @Test
    fun seasonalStations_areFoundInTheBundledList() {
        val list = LiveParse.parse(java.io.File("src/main/assets/stations.csv").readText(Charsets.UTF_8))
        val xmas = Seasons.stationsFor(Seasons.christmas, list).map { it.title }
        assertTrue(xmas.contains("Christmas Old Time"))
        val spooky = Seasons.stationsFor(Seasons.halloween, list).map { it.title }
        assertTrue(spooky.contains("CRAGG Horror and Halloween"))
    }

    @Test
    fun nowPlaying_isTidiedAndPlaceholdersAreDropped() {
        assertEquals("Suspense - The Dark Tower", LiveParse.cleanNowPlaying("  Suspense  -  The Dark Tower ", "Some Station"))
        assertEquals("", LiveParse.cleanNowPlaying(null, "Some Station"))
        assertEquals("", LiveParse.cleanNowPlaying("-", "Some Station"))
        assertEquals("", LiveParse.cleanNowPlaying("Unknown", "Some Station"))
        assertEquals("", LiveParse.cleanNowPlaying("some station", "Some Station"))
        assertTrue(LiveParse.cleanNowPlaying("x".repeat(300), "S").length <= 121)
    }
}
