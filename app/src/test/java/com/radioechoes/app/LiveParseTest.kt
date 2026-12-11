package com.radioechoes.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the live station list that ships with the app (assets/stations.csv) and the reader for it. */
class LiveParseTest {
    private fun stationsText(): String = File("src/main/assets/stations.csv").readText(Charsets.UTF_8)

    @Test
    fun csv_handlesQuotesCommasAndWindowsLineEnds() {
        val rows = LiveParse.parseCsv("\uFEFFtitle,location,stream_url\r\n\"A, B\",\"say \"\"hi\"\"\",http://x/y\r\n\r\n")
        assertEquals(2, rows.size)
        assertEquals(listOf("A, B", "say \"hi\"", "http://x/y"), rows[1])
        assertEquals("title", rows[0][0])
    }

    @Test
    fun stations_areReadAndSorted() {
        val list = LiveParse.parse(stationsText())
        assertTrue(list.size >= 100)
        assertEquals(list.map { it.title.lowercase() }.sorted(), list.map { it.title.lowercase() })
        assertTrue(list.all { it.url.startsWith("http://") || it.url.startsWith("https://") })
    }

    @Test
    fun stations_haveNoRepeatedAddressesAndEveryIdIsUniqueAndInTheLiveBand() {
        val list = LiveParse.parse(stationsText())
        assertEquals(list.size, list.map { it.url.lowercase().trimEnd('/') }.toSet().size)
        assertEquals(list.size, list.map { it.id }.toSet().size)
        assertTrue(list.all { it.id in LIVE_ID_MIN..LIVE_ID_MAX })
        assertTrue(list.all { it.toEpisode().isLive })
    }

    @Test
    fun liveIds_neverTouchWebsiteOrArchiveEpisodes() {
        val archiveLowest = -1 - 0x3fffffff
        assertTrue(LIVE_ID_MAX < archiveLowest)
        val e = Episode(archiveLowest, "x")
        assertFalse(e.isLive)
        assertFalse(Episode(12345, "x").isLive)
    }

    @Test
    fun repeatedStations_keepOnlyTheFirst() {
        val csv = "title,location,country,genres,stream_url\n" +
            "One,Internet Only,,Comedy,http://a/stream\n" +
            "Two,Internet Only,,Comedy,http://a/stream/\n" +
            "Three,London,United Kingdom,Drama|Old Time Radio,https://b/stream\n"
        val list = LiveParse.parse(csv)
        assertEquals(listOf("One", "Three"), list.map { it.title })
        assertEquals("Internet only", list[0].place)
        assertEquals("London, United Kingdom", list[1].place)
        assertEquals(listOf("Drama", "Old Time Radio"), list[1].tags)
    }

    @Test
    fun artwork_followsTheNameAndTags() {
        assertEquals("Western", LiveParse.artGenreOf("Americas OTR Western", listOf("Old Time Radio")))
        assertEquals("Drama", LiveParse.artGenreOf("Audio Drama Radio", listOf("Radio Drama")))
        assertEquals("Miscellaneous", LiveParse.artGenreOf("Box Old Time Radio", listOf("Old Time Radio")))
    }
}
