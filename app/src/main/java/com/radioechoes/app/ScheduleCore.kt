package com.radioechoes.app

import java.time.Instant
import java.time.ZoneId

/*
 * Scheduled recordings: when the next one starts, and how the list is saved. No Android classes here, so it can be tested on a computer.
 */

/**
 * One scheduled recording of a live station. [days] is a mask (bit 0 = Monday ... bit 6 = Sunday); 0 means "once", at [onceAtMs].
 * [minutes] is how long to record.
 */
class RecSchedule(
    val id: Int,
    val title: String,
    val url: String,
    val hour: Int,
    val minute: Int,
    val minutes: Int,
    val days: Int,
    val onceAtMs: Long,
    val enabled: Boolean
) {
    fun copy(enabled: Boolean = this.enabled, onceAtMs: Long = this.onceAtMs) =
        RecSchedule(id, title, url, hour, minute, minutes, days, onceAtMs, enabled)
}

object ScheduleCore {
    const val MAX_SCHEDULES = 12
    const val MIN_MINUTES = 5
    const val MAX_MINUTES = 240
    val DAY_NAMES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    /** The first start time after [afterMs], or null when there is none (switched off, or a one-time recording in the past). */
    fun nextStart(s: RecSchedule, afterMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
        if (!s.enabled) return null
        if (s.days == 0) return if (s.onceAtMs > afterMs) s.onceAtMs else null
        val today = Instant.ofEpochMilli(afterMs).atZone(zone).toLocalDate()
        for (i in 0..7) {
            val d = today.plusDays(i.toLong())
            if ((s.days and (1 shl (d.dayOfWeek.value - 1))) == 0) continue
            val t = d.atTime(s.hour, s.minute).atZone(zone).toInstant().toEpochMilli()
            if (t > afterMs) return t
        }
        return null
    }

    /** The next time [hour]:[minute] comes round after [nowMs] (today if it is still ahead, otherwise tomorrow). */
    fun onceAt(hour: Int, minute: Int, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val t = today.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
        return if (t > nowMs) t else today.plusDays(1).atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
    }

    /** What to show: "Mon Wed Fri · 20:00 · 30 min", "Every day · ...", or "Once · 20:00 · 30 min". */
    fun describe(s: RecSchedule): String {
        val days = when {
            s.days == 0 -> "Once"
            s.days == 127 -> "Every day"
            else -> DAY_NAMES.filterIndexed { i, _ -> (s.days and (1 shl i)) != 0 }.joinToString(" ")
        }
        val len = if (s.minutes >= 60 && s.minutes % 60 == 0) "${s.minutes / 60} h" else "${s.minutes} min"
        return "$days · %02d:%02d · $len".format(s.hour, s.minute)
    }

    /** "Today" or "Tomorrow" when [startMs] falls on that day as seen from [nowMs]; null for any other day. */
    fun dayWord(startMs: Long, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String? {
        val s = Instant.ofEpochMilli(startMs).atZone(zone).toLocalDate()
        val n = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        return when (s) {
            n -> "Today"
            n.plusDays(1) -> "Tomorrow"
            else -> null
        }
    }

    fun clampMinutes(m: Int): Int = m.coerceIn(MIN_MINUTES, MAX_MINUTES)

    fun nextId(list: List<RecSchedule>): Int = (list.maxOfOrNull { it.id } ?: 0) + 1

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')

    /** One line per schedule: id, address, name, hour, minute, minutes, days, once-at and on/off, separated by tabs. */
    fun encode(list: List<RecSchedule>): String =
        list.joinToString("\n") { s ->
            listOf(s.id, clean(s.url), clean(s.title), s.hour, s.minute, s.minutes, s.days, s.onceAtMs, if (s.enabled) 1 else 0).joinToString("\t")
        }

    /** Reads the saved lines back; a line that does not make sense is skipped. */
    fun decode(text: String): List<RecSchedule> =
        text.lines().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size < 9) return@mapNotNull null
            val id = p[0].toIntOrNull() ?: return@mapNotNull null
            val hour = p[3].toIntOrNull()?.takeIf { it in 0..23 } ?: return@mapNotNull null
            val minute = p[4].toIntOrNull()?.takeIf { it in 0..59 } ?: return@mapNotNull null
            val minutes = p[5].toIntOrNull() ?: return@mapNotNull null
            val days = p[6].toIntOrNull()?.takeIf { it in 0..127 } ?: return@mapNotNull null
            val once = p[7].toLongOrNull() ?: return@mapNotNull null
            if (p[1].isBlank()) return@mapNotNull null
            RecSchedule(id, p[2].ifBlank { "Radio" }, p[1], hour, minute, clampMinutes(minutes), days, once, p[8] == "1")
        }
}
