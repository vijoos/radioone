package com.radioechoes.app

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the site reader against pages saved from radioechoes.com. If the site changes, these fail first. */
class SiteTest {
    private fun fixture(name: String): String =
        javaClass.classLoader!!.getResourceAsStream("fixtures/$name")!!.bufferedReader(Charsets.UTF_8).use { it.readText() }

    private fun doc(name: String) = Jsoup.parse(fixture(name), "https://radioechoes.com/")

    @Test
    fun seriesPage_readsEveryEpisodeWithDateAndLength() {
        val p = Site.parsePage(doc("thunderbirds_series.html"), "Thunderbirds", false)
        assertEquals(14, p.episodes.size)
        val e = p.episodes[0]
        assertEquals("Episode 1 - Trapped In The Sky", e.title)
        assertEquals("1990.11.05", e.date)
        assertEquals("00:23:53", e.duration)
        assertEquals("Thunderbirds", e.series)
        assertTrue(p.episodes.all { it.date.isNotEmpty() && it.duration.isNotEmpty() })
    }

    @Test
    fun searchPage_readsRowsSeriesAndPaging() {
        val p = Site.parsePage(doc("search_jack_benny.html"), null, false)
        assertEquals(50, p.episodes.size)
        assertEquals(21, p.pages)
        assertEquals(1024, p.total)
        assertEquals("Jack Benny Program", p.episodes[0].series)
        assertEquals("Comedy", p.episodes[0].genre)
        val s = p.series.first { it.name == "Jack Benny Program" }
        assertEquals("816", s.count)
    }

    @Test
    fun secondSearchExample_hasFivePages() {
        val p = Site.parsePage(doc("search_broadway.html"), null, false)
        assertEquals(50, p.episodes.size)
        assertEquals(5, p.pages)
        assertEquals(201, p.total)
    }

    @Test
    fun genrePage_listsAllTwentyOneGenres() {
        val g = Site.parseGenres(doc("genres_accordion.html"))
        assertEquals(21, g.size)
        assertEquals("Adventure", g.first().key)
        assertEquals("5,177 episodes", g.first().label)
        listOf("SciFi", "Thriller", "Mystery", "Kids", "Quiz", "Western").forEach { k ->
            assertTrue("missing genre $k", g.any { it.key == k })
        }
    }

    @Test
    fun genreSeriesAnswer_listsSeriesWithCounts() {
        val p = Site.parseGenreSeries(fixture("genre_series_comedy.json"), "OTR-Comedy")
        assertEquals(7, p.series.size)
        assertEquals("15 Minutes Of Misery", p.series[0].name)
        assertEquals("6", p.series[0].count)
        val f = p.series.first { it.name == "Fibber McGee And Molly" }
        assertEquals("1,111", f.count)
        assertEquals("Ah! Happy Days", p.series.last().name)
    }

    @Test
    fun onThisDay_readsTitleSeriesDateAndLengthFromEachRow() {
        val p = Site.parsePage(doc("onthisday_dec5.html"), null, false)
        assertEquals(263, p.episodes.size)
        val e = p.episodes[0]
        assertEquals(82928, e.id)
        assertEquals("Tarzan Of The Apes - Episode 61 - The Mutineers Return", e.title)
        assertEquals("Tarzan", e.series)
        assertEquals("1932.12.05", e.date)
        assertEquals("00:11:49", e.duration)
        assertTrue(p.episodes.none { it.title.contains(" MB") })
        assertTrue(p.episodes.all { it.date.endsWith(".12.05") })
    }

    @Test
    fun shortDescriptions_areReadable() {
        val e = Episode(1, "The Hungry Dead", "Inner Sanctum", "1948.03.02", "00:29:30", "6 MB")
        assertEquals("Inner Sanctum · 2 Mar 1948 · 30 min", e.subtitle())
    }

    @Test
    fun queryParameters_areDecoded() {
        assertEquals("Ah! Happy Days", Site.param("/?page=series&series=Ah%21+Happy+Days", "series"))
        assertEquals("series", Site.param("/?page=series&series=X", "page"))
        assertEquals(null, Site.param("/?page=series", "series"))
    }
}
