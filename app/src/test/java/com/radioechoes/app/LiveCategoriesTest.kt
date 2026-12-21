package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveCategoriesTest {
    private fun st(title: String, vararg tags: String) =
        LiveStation(title, "Internet only", tags.toList(), "http://x/" + title.hashCode(), "Miscellaneous")

    @Test
    fun westernAndHorror() {
        assertEquals(listOf("Western"), LiveCategories.of("Gunsmoke Wild West", listOf("Old Time Radio")))
        assertTrue("Horror & Thriller" in LiveCategories.of("Horror Radio 24/7/365", listOf("Horror")))
        assertTrue("Horror & Thriller" in LiveCategories.of("Nightmare", listOf("Old Time Radio")))
    }

    @Test
    fun musicStations_areMusic_butOtrStationsTaggedOldiesAreNot() {
        assertTrue("Music" in LiveCategories.of("WZQR Gold Big Band", listOf("Oldies")))
        assertTrue("Music" in LiveCategories.of("ROK Classic Jazz Central", listOf("Jazz")))
        assertTrue("Music" in LiveCategories.of("KBRD 680 AM", listOf("Oldies")))
        assertFalse("Music" in LiveCategories.of("WALM Old Time Radio", listOf("Oldies")))
        assertFalse("Music" in LiveCategories.of("Old Time Radio USA", listOf("Nostalgia")))
    }

    @Test
    fun theOldiesMusicTagAlone_doesNotMakeAComedyStationMusic() {
        val c = LiveCategories.of("1640 A.M. America OTR Comedy", listOf("Oldies Music"))
        assertEquals(listOf("Comedy"), c)
    }

    @Test
    fun aStationCanBelongToMoreThanOneCategory_andPlainOtrIsGeneral() {
        val c = LiveCategories.of("Pumpkin FM Adventure and Westerns", listOf("Oldies"))
        assertTrue("Western" in c && "Sci-Fi & Adventure" in c)
        assertTrue(LiveCategories.matches(st("Classic Old Time Radio", "Old Time Radio"), LiveCategories.GENERAL))
        assertFalse(LiveCategories.matches(st("Audio Drama Radio", "Old Time Radio"), LiveCategories.GENERAL))
    }

    @Test
    fun pills_needTwoStations_andKeepTheFixedOrder() {
        val list = listOf(
            st("Gunsmoke Wild West"), st("Hanks Western Old Time Radio"),
            st("Audio Drama Radio"), st("Mystery Theater Radio"), st("Christmas Old Time"), st("Classic Old Time Radio"), st("Hanks Old Time Radio")
        )
        assertEquals(listOf("Drama & Mystery", "Western", LiveCategories.GENERAL), LiveCategories.pills(list))
    }
}
