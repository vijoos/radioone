package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCoreTest {
    private fun st(name: String, standby: Boolean = false) =
        LiveStation(name, "Internet only", emptyList(), "http://x/$name", "Variety", standby)

    private fun show(name: String, count: Int, vararg genres: String) = ClassicInfo(name, genres.toList(), count)

    @Test
    fun classics_useTheWantedShowOfEachGenre_andLabelItWithThatGenre() {
        val all = listOf(
            show("The Jack Benny Program", 900, "Comedy"), show("Burns and Allen", 1200, "Comedy"),
            show("Dragnet", 500, "Detective"), show("Gunsmoke", 480, "Western"), show("Wild Wild West", 700, "Western"),
            show("X Minus One", 120, "SciFi"), show("Suspense", 1500, "Thriller", "Mystery"), show("Lux Radio Theatre", 800, "Drama")
        )
        val got = ClassicsCore.pickByGenre(all)
        assertEquals(listOf("Comedy", "Detective", "Western", "SciFi", "Thriller", "Drama"), got.map { it.genre })
        assertEquals(
            listOf("The Jack Benny Program", "Dragnet", "Gunsmoke", "X Minus One", "Suspense", "Lux Radio Theatre"),
            got.map { it.name }
        )
    }

    @Test
    fun classics_fallBackToTheBiggestShowOfTheGenre_andNeverRepeatAShow() {
        val all = listOf(
            show("Small Comedy", 10, "Comedy"), show("Big Comedy", 99, "Comedy"),
            show("Cowboys", 50, "Western", "Detective"), show("Detective Two", 20, "Detective"),
            show("Space", 5, "SciFi"), show("Chills", 8, "Thriller"), show("Plays", 7, "Drama")
        )
        val got = ClassicsCore.pickByGenre(all)
        assertEquals(6, got.size)
        assertEquals(got.map { it.name }.toSet().size, got.size)
        assertEquals("Big Comedy", got[0].name)
        // "Cowboys" is a Western; the Detective slot then takes the next detective show
        assertEquals("Cowboys", got.first { it.genre == "Western" }.name)
        assertEquals("Detective Two", got.first { it.genre == "Detective" }.name)
        assertEquals(got.map { it.genre }.toSet().size, got.size)
    }

    @Test
    fun classics_aGenreWithNoShows_isFilledFromAnotherGenre_andSmallListsWork() {
        val all = listOf(show("A", 5, "Comedy"), show("B", 4, "Detective"), show("C", 3, "Adventure"), show("D", 2, "Mystery"))
        val got = ClassicsCore.pickByGenre(all)
        assertEquals(listOf("A", "B", "C", "D"), got.map { it.name })
        assertEquals(got.map { it.genre }.toSet().size, got.size)
        assertEquals(0, ClassicsCore.pickByGenre(emptyList()).size)
        assertEquals("Sci-Fi", ClassicsCore.label("SciFi"))
    }

    @Test
    fun liveRow_isRecentFirst_thenLast_thenStarred_thenDailyPicks() {
        val all = (1..30).map { st("S$it", standby = it % 5 == 0) }
        val favs = listOf("http://x/S7", "http://x/S5", "http://x/S20")
        val recents = listOf("http://x/S12", "http://x/S3")
        val out = LiveRowCore.pick(all, recents, "http://x/S9", favs, 100L)
        assertEquals(6, out.size)
        assertEquals(listOf("S12", "S3", "S9", "S7"), out.take(4).map { it.title })
        // not alphabetical: the order of playing is kept
        assertEquals(listOf("S12", "S3"), out.take(2).map { it.title })
        assertEquals(out.map { it.url }.toSet().size, out.size)
    }

    @Test
    fun liveRow_recentsKeepTheirOrder_evenWhenThereAreSix() {
        val all = (1..30).map { st("S$it") }
        val recents = listOf("http://x/S30", "http://x/S2", "http://x/S17", "http://x/S9", "http://x/S1", "http://x/S25", "http://x/S4")
        val out = LiveRowCore.pick(all, recents, "", emptyList(), 5L)
        assertEquals(listOf("S30", "S2", "S17", "S9", "S1", "S25"), out.map { it.title })
    }

    @Test
    fun liveRow_sameSeedSameRow_newSeedNewRow_andSmallOrOddListsWork() {
        val all = (1..60).map { st("S$it") }
        val a = LiveRowCore.pick(all, emptyList(), "", emptyList(), 1L).map { it.title }
        assertEquals(a, LiveRowCore.pick(all, emptyList(), "", emptyList(), 1L).map { it.title })
        assertTrue(a != LiveRowCore.pick(all, emptyList(), "", emptyList(), 2L).map { it.title })
        assertEquals(6, a.size)
        assertEquals(2, LiveRowCore.pick(listOf(st("A"), st("B")), emptyList(), "", emptyList(), 1L).size)
        assertEquals(0, LiveRowCore.pick(emptyList(), listOf("http://x/A"), "http://x/A", listOf("http://x/A"), 1L).size)
        // a station that is no longer in the list is ignored; the same station is never shown twice
        val one = LiveRowCore.pick(listOf(st("A")), listOf("http://gone", "http://x/A"), "http://x/A", listOf("http://x/A"), 1L)
        assertEquals(1, one.size)
        assertFalse(one.isEmpty())
    }
}
