package com.radioechoes.app

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCoreTest {
    private fun shows(n: Int, covered: Int) = (1 until n + 1).map { WallShow("Show $it", "Comedy", it <= covered) }

    @Test
    fun wall_isTheSameForTheSameSeed_andNewForANewOne() {
        val all = shows(80, 60)
        val a = WallCore.choose(all, WallCore.seed(20000, 0), 30).map { it.name }
        val b = WallCore.choose(all, WallCore.seed(20000, 0), 30).map { it.name }
        val c = WallCore.choose(all, WallCore.seed(20000, 1), 30).map { it.name }
        val d = WallCore.choose(all, WallCore.seed(20001, 0), 30).map { it.name }
        assertEquals(a, b)
        assertTrue(a != c)
        assertTrue(a != d)
    }

    @Test
    fun wall_hasNoRepeats_prefersCovers_andNeverExceedsTheLimit() {
        val all = shows(80, 60) + listOf(WallShow("show 3", "Drama", false), WallShow("SHOW-4!", "Drama", true))
        val w = WallCore.choose(all, 5L, 30)
        assertEquals(30, w.size)
        assertEquals(30, w.map { it.name.lowercase().filter { ch -> ch.isLetterOrDigit() } }.toSet().size)
        assertTrue(w.all { it.hasCover })
    }

    @Test
    fun wall_fillsWithPlainShowsOnlyWhenCoversAreScarce() {
        // plenty of covers: at most a quarter of the wall is genre artwork
        val rich = WallCore.choose(shows(80, 25), 1L, 30)
        assertEquals(30, rich.size)
        assertTrue(rich.count { !it.hasCover } <= 7)
        // few covers: the wall is filled up with the rest
        val poor = WallCore.choose(shows(80, 5), 1L, 30)
        assertEquals(30, poor.size)
        assertEquals(5, poor.count { it.hasCover })
        // tiny catalogue: whatever there is
        assertEquals(3, WallCore.choose(shows(3, 1), 1L, 30).size)
        assertEquals(0, WallCore.choose(emptyList(), 1L, 30).size)
    }

    @Test
    fun rows_dealEveryShowToExactlyOneRow() {
        val tiles = WallCore.choose(shows(60, 60), 9L, 30)
        val rows = WallCore.rows(tiles, 3)
        assertEquals(3, rows.size)
        assertEquals(30, rows.sumOf { it.size })
        assertEquals(30, rows.flatten().map { it.name }.toSet().size)
        assertTrue(rows.all { it.size == 10 })
        assertEquals(listOf(emptyList<WallShow>(), emptyList(), emptyList()), WallCore.rows(emptyList(), 3))
    }

    @Test
    fun nudge_picksTheLeastHeardGenre_andRotatesAmongTies() {
        val heard = NudgeCore.GENRES.associateWith { 5 }.toMutableMap()
        heard["Western"] = 0
        assertEquals("Western", NudgeCore.pick(heard, 10)!!.genre)
        assertEquals("Western", NudgeCore.pick(heard, 200)!!.genre)
        heard["Drama"] = 0
        val picks = (1..40).map { NudgeCore.pick(heard, it)!!.genre }.toSet()
        assertEquals(setOf("Western", "Drama"), picks)
        // nothing heard at all: every genre gets its turn over the year
        val all = (1..365).map { NudgeCore.pick(emptyMap(), it)!!.genre }.toSet()
        assertEquals(NudgeCore.GENRES.toSet(), all)
        // the same day always gives the same suggestion
        assertEquals(NudgeCore.pick(emptyMap(), 77)!!.genre, NudgeCore.pick(emptyMap(), 77)!!.genre)
    }

    @Test
    fun nudge_wordsAreRightForNoneOneAndMany() {
        assertEquals("You haven't heard any Sci-Fi yet.", NudgeCore.headline(Nudge("SciFi", 0)))
        assertEquals("Only one Western show so far.", NudgeCore.headline(Nudge("Western", 1)))
        assertEquals("Only 3 Western shows so far.", NudgeCore.headline(Nudge("Western", 3)))
    }

    @Test
    fun greeting_followsTheHour_andTheSeasonGetsASign() {
        val plain = LocalDate.of(2026, 6, 10)
        assertEquals("Good morning", AtmosphereCore.of(5, plain).greeting)
        assertEquals("Good morning", AtmosphereCore.of(11, plain).greeting)
        assertEquals("Good afternoon", AtmosphereCore.of(12, plain).greeting)
        assertEquals("Good evening", AtmosphereCore.of(17, plain).greeting)
        assertEquals("Good night", AtmosphereCore.of(21, plain).greeting)
        assertEquals("Still up?", AtmosphereCore.of(2, plain).greeting)
        (0..23).forEach { assertTrue(AtmosphereCore.of(it, plain).greeting.isNotBlank()) }
        assertEquals("", AtmosphereCore.of(9, plain).badge)
        assertTrue(AtmosphereCore.of(9, LocalDate.of(2026, 12, 20)).badge.isNotEmpty())
        assertTrue(AtmosphereCore.of(9, LocalDate.of(2026, 10, 20)).badge.isNotEmpty())
        assertNotNull(AtmosphereCore.of(9, plain).tint)
        assertFalse(AtmosphereCore.of(9, LocalDate.of(2026, 12, 20)).badge == AtmosphereCore.of(9, LocalDate.of(2026, 10, 20)).badge)
    }
}
