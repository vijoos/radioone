package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RatingCoreTest {
    private fun ep(id: Int, title: String = "T$id") = Episode(id, title, "Series", "1948-03-02", "30", "", "Drama", "")
    private fun r(id: Int, stars: Int, at: Long, note: String = "") = RatingCore.Rating(ep(id), stars, note, at)

    @Test
    fun upsertReplacesTheEarlierRatingOfTheSameEpisode() {
        val l = RatingCore.upsert(RatingCore.upsert(emptyList(), r(1, 3, 10)), r(1, 5, 20, "great"))
        assertEquals(1, l.size)
        assertEquals(5, l[0].stars)
        assertEquals("great", l[0].note)
        assertTrue(RatingCore.remove(l, 1).isEmpty())
    }

    @Test
    fun best_isHighestStarsFirst_thenNewest() {
        val b = RatingCore.best(listOf(r(1, 4, 10), r(2, 5, 5), r(3, 4, 30), r(4, 2, 99)))
        assertEquals(listOf(2, 3, 1, 4), b.map { it.ep.id })
    }

    @Test
    fun roundTrip_keepsEpisodeStarsNoteAndTime() {
        val back = RatingCore.decode(RatingCore.encode(listOf(r(7, 4, 123, "a note"), r(8, 1, 5))))
        assertEquals(2, back.size)
        assertEquals("T7", back[0].ep.title)
        assertEquals(4, back[0].stars)
        assertEquals("a note", back[0].note)
        assertEquals(123L, back[0].atMs)
        assertTrue(RatingCore.decode("garbage").isEmpty())
    }

    @Test
    fun mergeKeepsExistingRatings_andStarsText() {
        val m = RatingCore.merge(listOf(r(1, 5, 1)), listOf(r(1, 2, 9), r(2, 3, 9)))
        assertEquals(listOf(1, 2), m.map { it.ep.id })
        assertEquals(5, m[0].stars)
        assertEquals("★★★☆☆", RatingCore.starsText(3))
        assertEquals("★☆☆☆☆", RatingCore.starsText(0))
    }

    @Test
    fun backupCarriesRatingsAndFollows() {
        val text = Backup.export(
            emptyList(), emptyList(), emptyList(), emptyList(),
            ratings = listOf(r(3, 5, 77, "keeper")),
            follows = listOf(FollowCore.Follow("The Whistler", FollowCore.RECORD))
        )
        val d = Backup.parse(text)
        assertEquals(1, d.ratings.size)
        assertEquals("keeper", d.ratings[0].note)
        assertEquals(FollowCore.RECORD, FollowCore.modeOf(d.follows, "the whistler"))
        // an older backup without these parts still loads
        val old = Backup.parse(Backup.export(emptyList(), emptyList(), emptyList(), emptyList()))
        assertTrue(old.ratings.isEmpty() && old.follows.isEmpty())
    }
}
