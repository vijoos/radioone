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

    /** A small list with working and standby stations (the shipped list has no standby ones any more). */
    private fun mixedText(): String = "title,location,country,genres,stream_url,status\n" +
        "Delta,Internet Only,,Comedy,http://d/1,working\n" +
        "Alpha,Internet Only,,Comedy,http://a/1,working\n" +
        "Golf,Internet Only,,Comedy,http://g/1,standby\n" +
        "Charlie,Internet Only,,Comedy,http://c/1,working\n" +
        "Echo,Internet Only,,Comedy,http://e/1,standby\n" +
        "Bravo,Internet Only,,Comedy,http://b/1,working\n" +
        "Foxtrot,Internet Only,,Comedy,http://f/1,standby\n"

    @Test
    fun shippedStations_areAllWorkingOnes_readAndSorted() {
        val list = LiveParse.parse(stationsText())
        assertTrue("expected the whole list, got ${list.size}", list.size >= 90)
        assertTrue("the shipped list has no standby stations", list.none { it.standby })
        val titles = list.map { it.title.lowercase() }
        assertEquals(titles.sorted(), titles)
        assertTrue(list.all { it.url.startsWith("http://") || it.url.startsWith("https://") })
    }

    @Test
    fun mixedList_isSortedWorkingFirstThenStandby() {
        val list = LiveParse.parse(mixedText())
        assertEquals(listOf("Alpha", "Bravo", "Charlie", "Delta", "Echo", "Foxtrot", "Golf"), list.map { it.title })
        assertEquals(listOf(false, false, false, false, true, true, true), list.map { it.standby })
    }

    @Test
    fun standbyStations_comeLastAndAreSkippedWhenMovingOn() {
        val list = LiveParse.parse(mixedText())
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
    fun autoSkip_stepsThroughTheListGreyOrNot() {
        val list = LiveParse.parse(mixedText())
        val firstGrey = list.first { it.standby }
        val lastWorking = list.last { !it.standby }
        // from the last working station the very next one is the first grey station
        assertEquals(firstGrey.id, LiveParse.nextInList(list, lastWorking.id, emptySet())!!.id)
        // a grey station steps to the next grey station, not over them
        val greys = list.filter { it.standby }
        assertEquals(greys[1].id, LiveParse.nextInList(list, greys[0].id, emptySet())!!.id)
        // after the very last station it wraps to the first
        assertEquals(list.first().id, LiveParse.nextInList(list, list.last().id, emptySet())!!.id)
        // stations already tried are passed over; when all have been tried there is none left
        assertEquals(greys[2].id, LiveParse.nextInList(list, greys[0].id, setOf(greys[1].id))!!.id)
        assertNull(LiveParse.nextInList(list, list[0].id, list.map { it.id }.toSet()))
    }

    @Test
    fun savedResults_moveStationsBetweenWorkingAndStandby() {
        val csv = "title,location,country,genres,stream_url,status\n" +
            "A,Internet Only,,Comedy,http://a/1,working\n" +
            "B,Internet Only,,Comedy,http://b/1,standby\n" +
            "C,Internet Only,,Comedy,http://c/1,working\n"
        val base = LiveParse.parse(csv)
        assertEquals(listOf("A", "C", "B"), base.map { it.title })
        val after = LiveParse.withHealth(base, mapOf("http://b/1" to true, "http://a/1" to false))
        assertEquals(listOf("B", "C", "A"), after.map { it.title })
        assertEquals(listOf(false, false, true), after.map { it.standby })
    }

    @Test
    fun favourites_goFirst_keepingTheOrderInsideEachGroup() {
        val csv = "title,location,country,genres,stream_url,status\n" +
            "A,Internet Only,,Comedy,http://a/1,working\n" +
            "B,Internet Only,,Comedy,http://b/1,standby\n" +
            "C,Internet Only,,Comedy,http://c/1,working\n" +
            "D,Internet Only,,Comedy,http://d/1,working\n"
        val base = LiveParse.parse(csv)
        assertEquals(listOf("A", "C", "D", "B"), base.map { it.title })
        // no favourites: the list is unchanged
        assertEquals(base, LiveParse.withFavourites(base, emptyList()))
        // working favourites first, then standby favourites, then the rest
        val out = LiveParse.withFavourites(base, listOf("http://b/1", "http://d/1"))
        assertEquals(listOf("D", "B", "A", "C"), out.map { it.title })
        // an address that is not in the list does nothing
        assertEquals(base, LiveParse.withFavourites(base, listOf("http://zzz/1")))
        // scanning and Next/Previous use working stations only, favourites first
        assertEquals("A", LiveParse.nextStation(out, out[0].id, 1)!!.title)
        assertEquals("D", LiveParse.nextStation(out, out.last().id, 1)!!.title)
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
