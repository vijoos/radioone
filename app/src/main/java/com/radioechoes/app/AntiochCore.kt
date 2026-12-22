package com.radioechoes.app

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/*
 * The daily programme of the Antioch OTR station (radio.macinmind.com), shown in Indian time.
 * The station publishes one fixed daily table in US Central time. The times are converted with the real time zones,
 * so they move by one hour in the US summer (India has no summer time). No Android classes here, so it can be tested on a computer.
 */
object AntiochCore {
    const val STATION_ZONE = "America/Chicago"
    const val SHOW_ZONE = "Asia/Kolkata"

    /** One programme slot, in the station's own clock (24 hours). It runs until the next slot starts. */
    data class Slot(val hour: Int, val minute: Int, val name: String)

    /** One line to show: when it starts (Indian time), what it is, and whether it is on the air now. */
    data class Row(val startMs: Long, val endMs: Long, val name: String, val timeText: String, val onNow: Boolean, val title: String = name)

    /** The station's daily table, in order through the day (station time). */
    val SLOTS: List<Slot> = listOf(
        Slot(0, 0, "Mystery/Thriller"),
        Slot(1, 0, "Suspense"),
        Slot(2, 0, "The Whistler"),
        Slot(3, 0, "Police Stories"),
        Slot(4, 0, "Detective"),
        Slot(5, 0, "Science Fiction/Spy Stories"),
        Slot(5, 30, "Game Shows"),
        Slot(6, 0, "Comedy Shows"),
        Slot(7, 0, "Family Comedy"),
        Slot(8, 0, "Frontier Stories"),
        Slot(9, 0, "Matinee Theater"),
        Slot(10, 0, "Police Stories Replay"),
        Slot(11, 0, "Detective Replay"),
        Slot(12, 0, "The Whistler Replay"),
        Slot(13, 0, "Suspense Replay"),
        Slot(14, 0, "Mystery/Thriller Replay"),
        Slot(15, 0, "Serials"),
        Slot(15, 30, "Science Fiction/Spy Stories Replay"),
        Slot(16, 0, "Matinee Theater Replay"),
        Slot(17, 0, "Frontier Stories Replay"),
        Slot(18, 0, "Family Comedy Replay"),
        Slot(19, 0, "Comedy Shows Replay"),
        Slot(20, 0, "Game Shows Replay"),
        Slot(20, 30, "Serials Replay"),
        Slot(21, 0, "Police Stories Replay"),
        Slot(22, 0, "Detective Replay"),
        Slot(23, 0, "The Whistler Replay")
    )

    /** True for the Antioch station entries in the station list (by name). */
    fun isAntioch(title: String): Boolean = title.contains("antioch", ignoreCase = true)

    /** "4:30 AM" style, written by hand so it never depends on the phone's language. */
    fun clock(h24: Int, minute: Int): String {
        val h12 = when (val h = h24 % 12) { 0 -> 12; else -> h }
        return "%d:%02d %s".format(h12, minute, if (h24 < 12) "AM" else "PM")
    }

    /** A start time in Indian time ("4:30 AM"), with " tomorrow" added when it falls on the next Indian day. */
    fun timeText(startMs: Long, nowMs: Long, showZone: ZoneId = ZoneId.of(SHOW_ZONE)): String {
        val local = Instant.ofEpochMilli(startMs).atZone(showZone)
        val nowIndia: LocalDate = Instant.ofEpochMilli(nowMs).atZone(showZone).toLocalDate()
        var text = clock(local.hour, local.minute)
        if (java.time.temporal.ChronoUnit.DAYS.between(nowIndia, local.toLocalDate()) == 1L) text += " tomorrow"
        return text
    }

    /**
     * The programme from the slot on the air at [nowMs] onwards: [count] rows (the first is "on now"), with the start
     * times in Indian time ("12:30 AM tomorrow" when a start falls on the next Indian day).
     */
    fun rows(
        nowMs: Long,
        count: Int = 4,
        stationZone: ZoneId = ZoneId.of(STATION_ZONE),
        showZone: ZoneId = ZoneId.of(SHOW_ZONE)
    ): List<Row> {
        val today: LocalDate = Instant.ofEpochMilli(nowMs).atZone(stationZone).toLocalDate()
        val starts = ArrayList<Pair<Long, String>>()
        for (d in -1L..2L) {
            val date = today.plusDays(d)
            for (s in SLOTS) {
                val at = ZonedDateTime.of(date.year, date.monthValue, date.dayOfMonth, s.hour, s.minute, 0, 0, stationZone)
                starts.add(at.toInstant().toEpochMilli() to s.name)
            }
        }
        starts.sortBy { it.first }
        val first = starts.indexOfLast { it.first <= nowMs }.coerceAtLeast(0)
        val out = ArrayList<Row>()
        var i = first
        while (out.size < count && i + 1 < starts.size) {
            val (start, name) = starts[i]
            val end = starts[i + 1].first
            out.add(Row(start, end, name, timeText(start, nowMs, showZone), onNow = i == first))
            i++
        }
        return out
    }
}
