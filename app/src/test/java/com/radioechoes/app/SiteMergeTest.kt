package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteMergeTest {
    private fun archiveEp(id: Int, title: String, date: String, url: String = "https://archive.org/download/x/$id.mp3") =
        Episode(id, title, "Lights Out", date, "00:29:00", "", "Horror", url)

    private fun siteEp(id: Int, title: String, date: String) =
        Episode(id, title, "Lights Out", date, "00:29:10", "6 MB", "Thriller")

    @Test
    fun sameDate_becomesOneEpisodeWithASecondSource() {
        val a = archiveEp(-1, "Cat Wife", "1942.01.02")
        val s = siteEp(500, "The Cat Wife", "1942.01.02")
        val m = SiteMerge.merge(listOf(a), listOf(s), preferSite = false)
        assertEquals(1, m.size)
        assertEquals(-1, m[0].id)
        assertEquals(a.url, m[0].url)
        assertEquals(listOf("re://episode/500"), m[0].alts)
    }

    @Test
    fun siteOnlyEpisodes_areAdded() {
        val m = SiteMerge.merge(listOf(archiveEp(-1, "A", "1942.01.02")), listOf(siteEp(7, "B", "1943.05.05")), false)
        assertEquals(2, m.size)
        assertEquals("", m[1].url)
        assertTrue(m[1].alts.isEmpty())
    }

    @Test
    fun undatedArchiveEpisode_getsTheDateFromTheSiteByTitle() {
        val a = archiveEp(-1, "Buried Alive", "")
        val s = siteEp(9, "Buried Alive!", "1940.12.01")
        val m = SiteMerge.merge(listOf(a), listOf(s), false)
        assertEquals(1, m.size)
        assertEquals("1940.12.01", m[0].date)
    }

    @Test
    fun untitledArchiveEpisode_getsTheSiteTitle() {
        val a = archiveEp(-1, "Untitled episode", "1942.01.02")
        val s = siteEp(9, "Cat Wife", "1942.01.02")
        assertEquals("Cat Wife", SiteMerge.merge(listOf(a), listOf(s), false)[0].title)
    }

    @Test
    fun siteFirst_playsFromTheSiteAndFallsBackToTheArchive() {
        val a = archiveEp(-1, "Cat Wife", "1942.01.02")
        val s = siteEp(500, "Cat Wife", "1942.01.02")
        val m = SiteMerge.merge(listOf(a), listOf(s), preferSite = true)[0]
        assertEquals(500, m.id)
        assertEquals("", m.url)
        assertEquals(listOf(a.url), m.alts)
    }

    @Test
    fun pickSeries_findsTheWebsiteName() {
        val index = listOf(
            SeriesItem("Jack Benny Program", "816"), SeriesItem("Jack Benny Show Specials", "10"),
            SeriesItem("Lux Radio Theater", "1,000"), SeriesItem("The Adventures Of Sam Spade", "120"),
            SeriesItem("Escape", "300"), SeriesItem("Escape To Adventure", "40")
        )
        assertEquals("Jack Benny Program", SiteMerge.pickSeries(index, listOf("Jack Benny")))
        assertEquals("Lux Radio Theater", SiteMerge.pickSeries(index, listOf("Lux Radio Theatre")))
        assertEquals("The Adventures Of Sam Spade", SiteMerge.pickSeries(index, listOf("Sam Spade")))
        assertEquals("Escape", SiteMerge.pickSeries(index, listOf("Escape")))
        assertNull(SiteMerge.pickSeries(index, listOf("Dragnet")))
    }
}
