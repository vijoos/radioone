package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtTest {
    @Test
    fun channelAndSiteGenreNames_mapToTheTwentyOneKeys() {
        assertEquals("SciFi", Art.key("Sci-Fi"))
        assertEquals("SciFi", Art.key("scifi"))
        assertEquals("Thriller", Art.key("Horror"))
        assertEquals("Detective", Art.key("Police"))
        assertEquals("Detective", Art.key("Detectives, Adventure"))
        assertEquals("Comedy", Art.key("comedy"))
        assertEquals("WW2", Art.key("WWII"))
        assertEquals("Miscellaneous", Art.key(""))
        assertEquals("Miscellaneous", Art.key("something new"))
    }

    @Test
    fun everyGenreHasAnIconAndColours() {
        assertEquals(21, Art.KEYS.size)
        for (k in Art.KEYS) {
            assertTrue("no icon for $k", Art.icon(k).isNotEmpty() && Art.icon(k) != "radio" || k == "Miscellaneous")
            assertTrue(Art.colors(k).first != Art.colors(k).second)
        }
    }

    @Test
    fun episodeGenre_usesItsOwnGenreFirst() {
        assertEquals("Western", Art.genreOf(Episode(1, "t", "Gunsmoke", "1950.01.01", "00:30:00", "", "Western")))
    }
}
