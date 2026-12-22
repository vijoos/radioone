package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class RecordPlanTest {
    private fun ms(iso: String) = Instant.parse(iso).toEpochMilli()
    private val utc = ZoneId.of("UTC")

    @Test
    fun aFutureShow_startsAMinuteEarly_andEndsAMinuteLate() {
        val start = ms("2026-12-22T10:00:00Z")
        val end = ms("2026-12-22T10:30:00Z")
        val p = RecordPlan.forRow(start, end, ms("2026-12-22T08:00:00Z"), utc)
        assertEquals(start - 60_000L, p.onceAtMs)
        assertEquals(9, p.hour)
        assertEquals(59, p.minute)
        assertEquals(32, p.minutes) // 31 minutes from 9:59 to 10:30, plus the minute at the end
    }

    @Test
    fun aShowThatIsAlreadyOn_startsAlmostAtOnce_andRecordsTheRest() {
        val now = ms("2026-12-22T10:10:00Z")
        val p = RecordPlan.forRow(ms("2026-12-22T10:00:00Z"), ms("2026-12-22T10:30:00Z"), now, utc)
        assertEquals(now + 5_000L, p.onceAtMs)
        assertEquals(21, p.minutes) // 20 minutes left, rounded up, plus one
    }

    @Test
    fun aShowAboutToEnd_isNeverShorterThanTheSmallestLength() {
        val now = ms("2026-12-22T10:29:00Z")
        val p = RecordPlan.forRow(ms("2026-12-22T10:00:00Z"), ms("2026-12-22T10:30:00Z"), now, utc)
        assertEquals(ScheduleCore.MIN_MINUTES, p.minutes)
    }

    @Test
    fun aVeryLongShow_isCappedAtTheLongestLength() {
        val p = RecordPlan.forRow(ms("2026-12-22T10:00:00Z"), ms("2026-12-22T18:00:00Z"), ms("2026-12-22T08:00:00Z"), utc)
        assertEquals(ScheduleCore.MAX_MINUTES, p.minutes)
    }

    private fun rec(id: Int, days: Int, once: Long, on: Boolean, title: String = "A", url: String = "u") =
        RecSchedule(id, title, url, 10, 0, 30, days, once, on)

    @Test
    fun duplicates_andFinishedOnes() {
        val now = 1_000_000L
        val list = listOf(rec(1, 0, now + 5000, true, "Show"), rec(2, 0, now - 5000, true), rec(3, 0, now + 9000, false), rec(4, 127, 0, true))
        assertTrue(RecordPlan.alreadyHas(list, "Show", "u", now))
        assertFalse(RecordPlan.alreadyHas(list, "Other", "u", now))
        assertFalse(RecordPlan.alreadyHas(list, "Show", "other-url", now))
        assertEquals(listOf(2, 3), RecordPlan.finishedIds(list, now))
    }

    private fun item(n: String, ageHours: Long, keep: Boolean = false, now: Long = 100L * 24 * 3600 * 1000) =
        TidyCore.Item(n, now - ageHours * 3600 * 1000, keep)

    @Test
    fun tidy_keepAll_deletesNothing() {
        val now = 100L * 24 * 3600 * 1000
        assertTrue(TidyCore.toDelete(listOf(item("a", 1), item("b", 5000)), 0, now).isEmpty())
    }

    @Test
    fun tidy_newestTen_removesOlderOnes_butNotFavouritesOrFreshFiles() {
        val now = 100L * 24 * 3600 * 1000
        val items = (1..14).map { item("f$it", it.toLong() * 2, now = now) }.toMutableList()
        items[12] = item("f13", 26, keep = true, now = now) // a favourite, 13th newest
        val del = TidyCore.toDelete(items, 1, now)
        assertEquals(listOf("f11", "f12", "f14"), del.sorted())
        assertFalse("f13" in del)
        // the newest file, saved 2 hours ago, is within the newest 10; a file saved 5 minutes ago is never touched
        val fresh = items + TidyCore.Item("brandnew", now - 5 * 60 * 1000L, false)
        assertFalse("brandnew" in TidyCore.toDelete(fresh, 1, now))
    }

    @Test
    fun tidy_thirtyDays_removesOnlyOldFiles() {
        val now = 100L * 24 * 3600 * 1000
        val items = listOf(item("new", 24, now = now), item("old", 24 * 31, now = now), item("oldFav", 24 * 90, keep = true, now = now))
        assertEquals(listOf("old"), TidyCore.toDelete(items, 3, now))
    }

    @Test
    fun continueIndex_picksTheFirstUnheardAfterTheFurthestHeard() {
        val ids = listOf(10, 11, 12, 13, 14)
        assertEquals(3, SeriesCore.continueIndex(ids, setOf(10, 11, 12)))
        assertEquals(4, SeriesCore.continueIndex(ids, setOf(10, 11, 13)))
        assertEquals(1, SeriesCore.continueIndex(ids, setOf(10)))
        assertNull(SeriesCore.continueIndex(ids, emptySet()))
        assertNull(SeriesCore.continueIndex(ids, setOf(14)))
        assertNull(SeriesCore.continueIndex(emptyList(), setOf(1)))
    }
}
