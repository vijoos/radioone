package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class AntiochCoreTest {
    private fun ms(iso: String) = Instant.parse(iso).toEpochMilli()

    @Test
    fun winter_frontierStoriesReplay_startsAt430_andFamilyComedyReplayAt530() {
        // 4:30 AM IST on 22 Dec 2026 is 5 PM US Central (CST, UTC-6).
        val r = AntiochCore.rows(ms("2026-12-21T23:00:00Z"), 3)
        assertEquals("Frontier Stories Replay", r[0].name)
        assertEquals("4:30 AM", r[0].timeText)
        assertTrue(r[0].onNow)
        assertEquals("Family Comedy Replay", r[1].name)
        assertEquals("5:30 AM", r[1].timeText)
        assertFalse(r[1].onNow)
        assertEquals("Comedy Shows Replay", r[2].name)
        assertEquals("6:30 AM", r[2].timeText)
    }

    @Test
    fun oneMinuteBeforeAChange_theEarlierShowIsStillOn() {
        val r = AntiochCore.rows(ms("2026-12-21T22:59:00Z"), 2)
        assertEquals("Matinee Theater Replay", r[0].name)
        assertEquals("3:30 AM", r[0].timeText)
        assertEquals("Frontier Stories Replay", r[1].name)
    }

    @Test
    fun summer_theIndianTimesMoveOneHourEarlier() {
        // 5 PM US Central in July is CDT (UTC-5) = 22:00 UTC = 3:30 AM IST the next day.
        val r = AntiochCore.rows(ms("2027-07-01T22:00:00Z"), 2)
        assertEquals("Frontier Stories Replay", r[0].name)
        assertEquals("3:30 AM", r[0].timeText)
        assertEquals("4:30 AM", r[1].timeText)
    }

    @Test
    fun aStartOnTheNextIndianDay_saysTomorrow() {
        // 12 PM CST = 11:30 PM IST; the 1 PM slot then starts at 12:30 AM IST, which is the next Indian day.
        val r = AntiochCore.rows(ms("2026-12-21T18:00:00Z"), 2)
        assertEquals("The Whistler Replay", r[0].name)
        assertEquals("11:30 PM", r[0].timeText)
        assertEquals("Suspense Replay", r[1].name)
        assertEquals("12:30 AM tomorrow", r[1].timeText)
    }

    @Test
    fun aWholeDay_hasEverySlotOnce_inOrder_andRowsJoinUp() {
        val r = AntiochCore.rows(ms("2026-12-21T23:00:00Z"), AntiochCore.SLOTS.size)
        assertEquals(27, r.size)
        for (i in 0 until r.size - 1) {
            assertTrue(r[i].startMs < r[i + 1].startMs)
            assertEquals(r[i].endMs, r[i + 1].startMs)
        }
        assertEquals(27, AntiochCore.SLOTS.size)
    }

    @Test
    fun clockAndStationName() {
        assertEquals("12:00 AM", AntiochCore.clock(0, 0))
        assertEquals("12:30 PM", AntiochCore.clock(12, 30))
        assertEquals("11:30 PM", AntiochCore.clock(23, 30))
        assertTrue(AntiochCore.isAntioch("ABN Antioch OTR"))
        assertTrue(AntiochCore.isAntioch("Antioch OTR (official stream)"))
        assertFalse(AntiochCore.isAntioch("Conyers Old Time 600 AM"))
    }
}
