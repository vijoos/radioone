package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class FollowCoreTest {
    private fun ms(iso: String) = Instant.parse(iso).toEpochMilli()
    private fun e(iso: String, text: String, cat: String = "X") = AntiochSchedule.Entry(ms(iso), cat, text)

    @Test
    fun showNames() {
        assertEquals("The Whistler", ShowName.showOf("The Whistler - Hired Alibi"))
        assertEquals("Just A Name", ShowName.showOf("Just A Name"))
        assertEquals(ShowName.key("The Whistler"), ShowName.key("the  whistler!"))
        assertEquals("The Lone Ranger", ShowName.searchFor(false, "The Lone Ranger", "The Origin of Tonto", ""))
        assertEquals("The Origin of Tonto", ShowName.searchFor(false, " ", " The Origin of Tonto ", ""))
        assertEquals("Lux Radio Theatre", ShowName.searchFor(true, "", "Antioch", "Lux Radio Theatre - The War Against Mrs. Hadley"))
        assertEquals("", ShowName.searchFor(true, "", "Antioch", ""))
    }

    @Test
    fun followsRoundTripAndChange() {
        var l = FollowCore.upsert(emptyList(), "The Whistler", FollowCore.RECORD)
        l = FollowCore.upsert(l, "Lux Radio Theatre", FollowCore.NOTIFY)
        l = FollowCore.upsert(l, "the whistler", FollowCore.NOTIFY) // same show: changes how it is followed
        assertEquals(2, l.size)
        assertEquals(FollowCore.NOTIFY, FollowCore.modeOf(l, "The Whistler"))
        val back = FollowCore.decode(FollowCore.encode(l))
        assertEquals(2, back.size)
        assertEquals(FollowCore.NOTIFY, FollowCore.modeOf(back, "Lux Radio Theatre"))
        assertNull(FollowCore.modeOf(FollowCore.remove(back, "Lux Radio Theatre"), "Lux Radio Theatre"))
        assertTrue(FollowCore.decode("not json").isEmpty())
    }

    @Test
    fun hits_pickUpcomingEpisodesOfFollowedShows_eachEpisodeOnce() {
        val entries = listOf(
            e("2026-12-22T08:00:00Z", "The Whistler - Hired Alibi"),       // already past
            e("2026-12-22T10:00:00Z", "The Whistler - Hired Alibi"),       // next airing
            e("2026-12-22T11:00:00Z", "Lux Radio Theatre - Mrs. Hadley"),  // not followed
            e("2026-12-22T12:00:00Z", "The Whistler - Hired Alibi"),       // a repeat of the same episode
            e("2026-12-23T02:00:00Z", "The Whistler - Next Story")         // a new episode
        )
        val hits = FollowCore.hits(entries, listOf(FollowCore.Follow("The Whistler", FollowCore.RECORD)), ms("2026-12-22T09:00:00Z"), emptySet())
        assertEquals(2, hits.size)
        assertEquals(ms("2026-12-22T10:00:00Z"), hits[0].entry.startMs)
        assertEquals(ms("2026-12-22T11:00:00Z"), hits[0].endMs)
        assertEquals("The Whistler - Next Story", hits[1].entry.text)
        // an episode already handled is skipped
        val again = FollowCore.hits(entries, listOf(FollowCore.Follow("The Whistler", FollowCore.NOTIFY)), ms("2026-12-22T09:00:00Z"), setOf(hits[0].epKey))
        assertEquals(1, again.size)
        assertEquals("The Whistler - Next Story", again[0].entry.text)
    }

    @Test
    fun hits_ignoreAShowThatStartsInAMinute() {
        val entries = listOf(e("2026-12-22T09:01:00Z", "The Whistler - Hired Alibi"))
        assertTrue(FollowCore.hits(entries, listOf(FollowCore.Follow("The Whistler", FollowCore.RECORD)), ms("2026-12-22T09:00:00Z"), emptySet()).isEmpty())
    }

    @Test
    fun reminderTime_andDoneList() {
        val start = ms("2026-12-22T10:00:00Z")
        assertEquals(start - 120_000L, FollowCore.reminderAt(start, ms("2026-12-22T09:00:00Z")))
        val now = ms("2026-12-22T09:59:30Z")
        assertEquals(now + 5_000L, FollowCore.reminderAt(start, now))
        assertEquals(300, FollowCore.trimDone((1..400).map { "k$it" }).size)
        assertEquals("k400", FollowCore.trimDone((1..400).map { "k$it" }).last())
    }

    @Test
    fun guide_groupsByIndianDay_startsAtTheShowOnNow_andFilters() {
        // 22 Dec 2026, 10:00 UTC = 3:30 PM IST.
        val entries = listOf(
            e("2026-12-22T09:00:00Z", "Old Show - Gone", "Early"),
            e("2026-12-22T09:30:00Z", "The Whistler - Hired Alibi", "Whistler Replay"),
            e("2026-12-22T10:30:00Z", "Lux Radio Theatre - Mrs. Hadley", "Matinee"),
            e("2026-12-22T20:00:00Z", "The Whistler - Next Story", "Whistler"),   // 1:30 AM IST on 23 Dec
            e("2026-12-24T01:00:00Z", "Quiet Please - Something", "Mystery")     // 6:30 AM IST on 24 Dec
        )
        val d = GuideCore.days(entries, ms("2026-12-22T10:00:00Z"), "")
        assertEquals(listOf("Today", "Tomorrow", "Thu 24 Dec"), d.map { it.label })
        assertEquals("The Whistler - Hired Alibi", d[0].rows[0].text)
        assertTrue(d[0].rows[0].onNow)
        assertEquals("3:00 PM", d[0].rows[0].timeText)
        assertEquals("1:30 AM", d[1].rows[0].timeText)
        val f = GuideCore.days(entries, ms("2026-12-22T10:00:00Z"), "whistler")
        assertEquals(2, f.sumOf { it.rows.size })
        assertFalse(f.flatMap { it.rows }.any { it.text.startsWith("Lux") })
        assertTrue(GuideCore.days(entries, ms("2026-12-25T10:00:00Z"), "").isEmpty())
        assertTrue(GuideCore.days(emptyList(), ms("2026-12-22T10:00:00Z"), "").isEmpty())
    }
}
