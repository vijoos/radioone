package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Test

class DialCoreTest {
    private fun st(name: String, working: Boolean = true) =
        LiveStation(name, "Internet only", emptyList(), "http://x/$name", "Variety", !working)

    @Test
    fun stopAt_wrapsBothWays() {
        assertEquals(0, DialCore.stopAt(0, 5))
        assertEquals(4, DialCore.stopAt(-1, 5))
        assertEquals(1, DialCore.stopAt(6, 5))
        assertEquals(0, DialCore.stopAt(3, 0))
    }

    @Test
    fun turnsTo_takesTheShortWayRound() {
        assertEquals(1, DialCore.turnsTo(0, 1, 6))
        assertEquals(-1, DialCore.turnsTo(0, 5, 6))
        assertEquals(DialCore.stopAt(DialCore.turnsTo(7, 3, 6), 6), 3)
    }

    @Test
    fun liveStops_areTheStarredOnesPlusTheLastPlayed() {
        val all = listOf(st("A"), st("B"), st("C"), st("D"))
        val favs = listOf("http://x/C", "http://x/A")
        assertEquals(listOf("A", "C"), DialCore.liveStops(all, favs, "").map { it.title })
        assertEquals(listOf("A", "C", "D"), DialCore.liveStops(all, favs, "http://x/D").map { it.title })
        // a last-played station that is already starred is not repeated
        assertEquals(listOf("A", "C"), DialCore.liveStops(all, favs, "http://x/A").map { it.title })
        assertEquals(emptyList<String>(), DialCore.liveStops(all, emptyList(), "").map { it.title })
    }

    @Test
    fun stepsFor_countsWholeStopsOfADrag() {
        assertEquals(0, DialCore.stepsFor(-30f, 56f))
        assertEquals(1, DialCore.stepsFor(-60f, 56f))
        assertEquals(-2, DialCore.stepsFor(120f, 56f))
    }
}
