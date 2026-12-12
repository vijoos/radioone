package com.radioechoes.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        val firstStandby = list.indexOfFirst { it.standby }
        val working = list.take(firstStandby).map { it.title.lowercase() }
        val standby = list.drop(firstStandby).map { it.title.lowercase() }
        assertEquals(working.sorted(), working)
        assertEquals(standby.sorted(), standby)
        assertTrue(list.drop(firstStandby).all { it.standby })
        assertTrue(list.all { it.url.startsWith("http://") || it.url.startsWith("https://") })
    }

    @Test
    fun standbyStations_comeLastAndAreSkippedWhenMovingOn() {
        val list = LiveParse.parse(stationsText())
        val working = list.filter { !it.standby }
        assertTrue(working.isNotEmpty() && list.any { it.standby })
        val a = working.first()
        assertEquals(working[1].id, LiveParse.nextStation(list, a.id, 1)!!.id)
        assertEquals(working.last().id, LiveParse.nextStation(list, a.id, -1)!!.id)
        assertEquals(a.id, LiveParse.nextStation(list, working.last().id, 1)!!.id)
        assertEquals(working[2].id, LiveParse.nextStation(list, a.id, 1, setOf(working[1].id))!!.id)
        assertTrue(!LiveParse.nextStation(list, list.first { it.standby }.id, 1)!!.standby)
        assertNull(LiveParse.nextStation(list, a.id, 1, working.map { it.id }.toSet()))
        assertNull(LiveParse.nextStation(emptyList(), null, 1))
    }

    @Test
    fun statusColumn_marksStandbyAndDropsDuplicates() {
        val csv = "title,location,country,genres,stream_url,status\n" +
            "A,Internet Only,,Comedy,http://a/1,working\n" +
            "B,Internet Only,,Comedy,http://b/1,standby\n" +
            "C,Internet Only,,Comedy,http://c/1,duplicate\n" +
            "D,Internet Only,,Comedy,http://d/1,Not Responding\n"
        val list = LiveParse.parse(csv)
        assertEquals(listOf("A", "B", "D"), list.map { it.title })
        assertEquals(listOf(false, true, true), list.map { it.standby })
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
