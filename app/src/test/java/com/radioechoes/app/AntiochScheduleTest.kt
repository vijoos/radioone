package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class AntiochScheduleTest {
    private fun ms(iso: String) = Instant.parse(iso).toEpochMilli()

    // Layout A: one cell per line, hourly headings in bold, a reel icon on some items, "&mdash;" or "---" as the heading dash.
    private val pageA = """
        <html><body><h3>Today, Monday, December 7, 2026</h3>
        <p><b>8:00 AM --- Frontier Stories</b></p>
        <table>
        <tr><td>8:00 AM - Challenge of the Yukon - Wed, Dec 7, 1949: (714) The Return of Tom Becket</td></tr>
        <tr><td>8:30 AM - The Lone Ranger - Wed, Dec 7, 1938: (915) The Origin of Tonto</td></tr>
        <tr><td>8:59 AM - Czech National Symphony Orchestra - Brahms - Symphony No. 2 in D Major, Op. 73 - IV. Allegro Con Spirito</td></tr>
        </table>
        <p><b>9:00 AM &mdash; Matinee Theater</b></p>
        <table><tr><td>9:00 AM <img src="reel.png"> Lux Radio Theatre - Mon, Dec 7, 1942: (374) The War Against Mrs. Hadley w/Edward Arnold &amp; Fay Bainter</td></tr></table>
        <p><b>5:00 PM --- Frontier Stories Replay</b></p>
        <table>
        <tr><td>5:00 PM - Challenge of the Yukon - Wed, Dec 7, 1949: (714) The Return of Tom Becket</td></tr>
        <tr><td>5:30 PM - The Lone Ranger - Wed, Dec 7, 1938: (915) The Origin of Tonto</td></tr>
        </table>
        <p><b>6:00 PM --- Family Comedy Replay</b></p>
        <table><tr><td>6:00 PM - The Aldrich Family - Sun, Dec 7, 1952: (562) The Lost Watch</td></tr></table>
        </body></html>
    """.trimIndent()

    // Layout B: the time and the text in separate cells, and the heading dash in its own cell.
    private val pageB = """
        <h3>Tuesday, December 8, 2026</h3>
        <table>
        <tr><td><b>12:00 AM</b></td><td><b>--- Mystery-Thriller</b></td></tr>
        <tr><td>12:00 AM</td><td>Lights Out - Tue, Dec 8, 1942: Scoop (Cemetary)</td></tr>
        <tr><td>12:28 AM</td><td>Quiet Please - Mon, Dec 8, 1947: (27) Some People Don't Die</td></tr>
        </table>
    """.trimIndent()

    @Test
    fun cleanTitle_dropsBroadcastDateAndEpisodeNumber() {
        assertEquals("The Whistler - Hired Alibi", AntiochSchedule.cleanTitle("The Whistler - Sun, Dec 5, 1948: (339) Hired Alibi"))
        assertEquals("Lights Out - Scoop (Cemetary)", AntiochSchedule.cleanTitle("Lights Out - Tue, Dec 8, 1942: Scoop (Cemetary)"))
        assertEquals("Spy Catcher - Double Agent", AntiochSchedule.cleanTitle("Spy Catcher - (23) Double Agent"))
        assertEquals("Speed Gibson - Messenger Arrives", AntiochSchedule.cleanTitle("Speed Gibson - Sat, Mar 25, 1939: (117/178) Messenger Arrives"))
        assertEquals("Superman - Batman's Great Mystery 10 of 11", AntiochSchedule.cleanTitle("Superman - Mon, Feb 16, 1948: (1666) Batman's Great Mystery 10 of 11"))
        assertEquals("You Bet Your Life - Secret Word 'Dust'", AntiochSchedule.cleanTitle("You Bet Your Life - Wed, Dec 7, 1949: Secret Word 'Dust'"))
        assertEquals("Barrie Craig, Confidential Investigator - The Paper Bullet", AntiochSchedule.cleanTitle("Barrie Craig, Confidential Investigator - Wed, Dec 5, 1951: The Paper Bullet"))
    }

    @Test
    fun cleanTitle_leavesMusicLinesAlone() {
        val m = "Czech National Symphony Orchestra - Brahms - Symphony No. 2 in D Major, Op. 73 - IV. Allegro Con Spirito"
        assertEquals(m, AntiochSchedule.cleanTitle(m))
        assertEquals("Just A Name", AntiochSchedule.cleanTitle("Just A Name"))
    }

    @Test
    fun parse_layoutA_readsTimesTitlesAndHeadings() {
        val e = AntiochSchedule.parse(pageA)
        assertEquals(7, e.size)
        // 5:30 PM US Central (CST) on 7 Dec 2026 = 23:30 UTC.
        val lr = e.first { it.text.startsWith("The Lone Ranger") && it.category == "Frontier Stories Replay" }
        assertEquals(ms("2026-12-07T23:30:00Z"), lr.startMs)
        assertEquals("The Lone Ranger - The Origin of Tonto", lr.text)
        assertEquals("Matinee Theater", e.first { it.text.startsWith("Lux Radio") }.category)
        assertEquals("Lux Radio Theatre - The War Against Mrs. Hadley w/Edward Arnold & Fay Bainter", e.first { it.text.startsWith("Lux") }.text)
        assertEquals("Frontier Stories", e[0].category)
    }

    @Test
    fun parse_layoutB_timeAndTextInSeparateCells() {
        val e = AntiochSchedule.parse(pageB)
        assertEquals(2, e.size)
        assertEquals("Lights Out - Scoop (Cemetary)", e[0].text)
        assertEquals("Mystery-Thriller", e[0].category)
        assertEquals(ms("2026-12-08T06:00:00Z"), e[0].startMs)
        assertEquals("Quiet Please - Some People Don't Die", e[1].text)
    }

    @Test
    fun rows_showTheEpisodeOnAir_inIndianTime() {
        val e = AntiochSchedule.parse(pageA)
        // 5:40 PM CST: The Lone Ranger (started 5:30 PM CST = 5:00 AM IST on 8 Dec) is on now.
        val r = AntiochSchedule.rows(e, ms("2026-12-07T23:40:00Z"), 3)
        assertEquals(2, r.size) // the page ends after the Aldrich Family
        assertEquals("The Lone Ranger - The Origin of Tonto (Frontier Stories Replay)", r[0].name)
        assertEquals("5:00 AM", r[0].timeText)
        assertTrue(r[0].onNow)
        assertEquals("The Aldrich Family - The Lost Watch (Family Comedy Replay)", r[1].name)
        assertEquals("5:30 AM", r[1].timeText)
    }

    @Test
    fun rows_staleOrMissingData_givesNothing_soTheHourlyTableIsUsed() {
        val e = AntiochSchedule.parse(pageA)
        assertTrue(AntiochSchedule.rows(e, ms("2026-12-08T06:00:00Z"), 3).isEmpty())
        assertTrue(AntiochSchedule.rows(e, ms("2026-12-01T06:00:00Z"), 3).isEmpty())
        assertTrue(AntiochSchedule.rows(emptyList(), ms("2026-12-07T23:40:00Z"), 3).isEmpty())
        assertTrue(AntiochSchedule.parse("<html>nothing useful</html>").isEmpty())
        assertTrue(AntiochSchedule.parse("").isEmpty())
    }

    @Test
    fun parse_itemsWithoutHeadings_takeTheHourlyCategoryFromTheTable() {
        val e = AntiochSchedule.parse("<h3>Monday, December 7, 2026</h3><table><tr><td>5:00 PM - Gunsmoke - Sat, Dec 5, 1953: (85) The Lamb</td></tr></table>")
        assertEquals(1, e.size)
        assertEquals("Frontier Stories Replay", e[0].category)
        assertEquals("Gunsmoke - The Lamb", e[0].text)
    }
}
