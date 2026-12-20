package com.radioechoes.app

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleCoreTest {
    private val z = ZoneId.of("Asia/Kolkata")
    private fun ms(y: Int, m: Int, d: Int, h: Int, mi: Int) = ZonedDateTime.of(y, m, d, h, mi, 0, 0, z).toInstant().toEpochMilli()
    private fun sched(days: Int, h: Int = 20, mi: Int = 0, once: Long = 0L, on: Boolean = true) =
        RecSchedule(1, "Antioch OTR", "http://x/stream", h, mi, 30, days, once, on)

    // 2026-12-19 is a Saturday
    @Test
    fun weekly_findsTheNextMatchingDay_today_orLater() {
        val monWedFri = sched(1 or 4 or 16)
        assertEquals(ms(2026, 12, 21, 20, 0), ScheduleCore.nextStart(monWedFri, ms(2026, 12, 19, 9, 0), z))
        val sat = sched(32)
        assertEquals(ms(2026, 12, 19, 20, 0), ScheduleCore.nextStart(sat, ms(2026, 12, 19, 9, 0), z))
        assertEquals(ms(2026, 12, 26, 20, 0), ScheduleCore.nextStart(sat, ms(2026, 12, 19, 20, 0), z))
        assertEquals(ms(2026, 12, 26, 20, 0), ScheduleCore.nextStart(sat, ms(2026, 12, 19, 21, 0), z))
    }

    @Test
    fun everyDay_isTodayIfAhead_otherwiseTomorrow() {
        val every = sched(127, 6, 30)
        assertEquals(ms(2026, 12, 20, 6, 30), ScheduleCore.nextStart(every, ms(2026, 12, 19, 7, 0), z))
        assertEquals(ms(2026, 12, 19, 6, 30), ScheduleCore.nextStart(every, ms(2026, 12, 19, 5, 0), z))
    }

    @Test
    fun once_isUsedOnlyWhileInTheFuture_andOffMeansNever() {
        val at = ms(2026, 12, 20, 20, 0)
        assertEquals(at, ScheduleCore.nextStart(sched(0, once = at), ms(2026, 12, 19, 9, 0), z))
        assertNull(ScheduleCore.nextStart(sched(0, once = at), at, z))
        assertNull(ScheduleCore.nextStart(sched(127, on = false), 0L, z))
    }

    @Test
    fun onceAt_isTodayIfAhead_otherwiseTomorrow() {
        assertEquals(ms(2026, 12, 19, 22, 15), ScheduleCore.onceAt(22, 15, ms(2026, 12, 19, 9, 0), z))
        assertEquals(ms(2026, 12, 20, 8, 0), ScheduleCore.onceAt(8, 0, ms(2026, 12, 19, 9, 0), z))
        assertEquals(ms(2026, 12, 20, 9, 0), ScheduleCore.onceAt(9, 0, ms(2026, 12, 19, 9, 0), z))
    }

    @Test
    fun describe_isReadable() {
        assertEquals("Mon Wed Fri · 20:00 · 30 min", ScheduleCore.describe(sched(1 or 4 or 16)))
        assertEquals("Every day · 06:05 · 30 min", ScheduleCore.describe(sched(127, 6, 5)))
        assertEquals("Once · 20:00 · 30 min", ScheduleCore.describe(sched(0)))
        assertEquals("Sat Sun · 20:00 · 2 h", ScheduleCore.describe(RecSchedule(1, "x", "u", 20, 0, 120, 32 or 64, 0, true)))
    }

    @Test
    fun saveAndLoad_roundTrip_andBadLinesAreSkipped() {
        val a = RecSchedule(3, "Tab\there\nname", "http://x/s?a=1", 7, 5, 45, 5, 0, true)
        val b = RecSchedule(9, "Other", "http://y/z", 23, 59, 240, 0, 1_800_000_000_000L, false)
        val back = ScheduleCore.decode(ScheduleCore.encode(listOf(a, b)))
        assertEquals(2, back.size)
        assertEquals("Tab\there\nname".replace('\t', ' ').replace('\n', ' '), back[0].title)
        assertEquals(listOf(3, 9), back.map { it.id })
        assertEquals(1_800_000_000_000L, back[1].onceAtMs)
        assertEquals(false, back[1].enabled)
        val bad = "x\n1\thttp://u\tT\t25\t0\t30\t0\t0\t1\n2\t\tT\t1\t1\t30\t0\t0\t1\n4\thttp://u\tT\t1\t1\t30\t200\t0\t1"
        assertEquals(0, ScheduleCore.decode(bad).size)
        assertEquals(0, ScheduleCore.decode("").size)
    }

    @Test
    fun lengthIsKeptSensible_andIdsDoNotRepeat() {
        assertEquals(5, ScheduleCore.clampMinutes(1))
        assertEquals(240, ScheduleCore.clampMinutes(9999))
        assertEquals(60, ScheduleCore.clampMinutes(60))
        assertEquals(1, ScheduleCore.nextId(emptyList()))
        assertEquals(10, ScheduleCore.nextId(listOf(sched(1), RecSchedule(9, "a", "u", 1, 1, 30, 1, 0, true))))
        assertTrue(ScheduleCore.MAX_SCHEDULES > 0)
    }

    @Test
    fun dayWord_saysTodayOrTomorrow_orNothing() {
        val now = ms(2026, 12, 20, 4, 12)
        assertEquals("Today", ScheduleCore.dayWord(ms(2026, 12, 20, 20, 0), now, z))
        assertEquals("Tomorrow", ScheduleCore.dayWord(ms(2026, 12, 21, 4, 10), now, z))
        assertNull(ScheduleCore.dayWord(ms(2026, 12, 23, 4, 10), now, z))
        // 04:10 typed at 04:12 means tomorrow: the window says so
        val tomorrow = ScheduleCore.onceAt(4, 10, now, z)
        assertEquals("Tomorrow", ScheduleCore.dayWord(tomorrow, now, z))
    }
}
