package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks reading OTRCAT's free daily episode list, using a real answer saved from their website. */
class OtrcatParseTest {
    private fun page(): String =
        javaClass.getResource("/fixtures/otrcat_yesterday.html")!!.readText(Charsets.UTF_8)

    @Test
    fun theDayHasFiveEpisodesWithTitlesAndMp3Addresses() {
        val day = OtrcatParse.parse(page())
        assertEquals("The following were broadcast yesterday, December 12th", day.heading)
        assertEquals(5, day.episodes.size)
        val first = day.episodes[0]
        assertEquals("Laurel & Hardy", first.title)
        assertEquals("This is Your Life", first.series)
        assertEquals("1954", first.year)
        assertEquals("https://www.otrcat.com/otr6/this_is_your_life_541212_laurel_n_hardy_otrcat.com_.mp3", first.mp3)
        assertEquals("https://www.otrcat.com/img/products/cds/cd_thisisyourlife.gif", first.image)
        assertTrue(day.episodes.all { it.mp3.endsWith(".mp3") })
    }

    @Test
    fun episodesGetTheirOwnIds() {
        val eps = OtrcatParse.parse(page()).episodes.map { it.asEpisode() }
        assertEquals(5, eps.map { it.id }.toSet().size)
        assertTrue(eps.all { it.id <= OTRCAT_ID_BASE && !it.isLive })
    }

    @Test
    fun otherPagesGiveNothing() {
        assertTrue(OtrcatParse.parse("").episodes.isEmpty())
        assertTrue(OtrcatParse.parse("<html>sorry</html>").episodes.isEmpty())
    }
}
