package com.radioechoes.app

/** Weekly station timetables: rows of "HH:MM" (GMT) and seven day columns, Monday first. */
object GridCore {
    data class Slot(val start: Long, val show: String)
    private const val DAY = 86_400_000L

    /** Stream address to Pumpkin FM schedule page, or null when we know of none. */
    fun pageFor(stream: String): String? {
        val key = Regex("(?:asurahosting|my-control-panel)\\.com/proxy/([a-z0-9]+)/").find(stream)?.groupValues?.get(1) ?: return null
        val slug = when (key) {
            "britcom1", "britcom2", "britcom3", "britcom4" -> "britcom-" + key.last() + "-schedule"
            "crimeinc" -> "crime-inc-schedule"
            "strangeradio" -> "strange-radio-schedule"
            "ventureradio" -> "venture-radio-schedules"
            "americangold" -> "american-gold-schedule"
            "1940sradio" -> "1940s-hs-schedule"
            "radioengland" -> "radio-britannia-schedule"
            "radiomalvernint" -> "radio-malvern-int-schedule"
            "malvernradiojrs" -> "1940s-radio-ls"
            else -> return null
        }
        return "https://pumpkinfm.com/$slug/"
    }

    fun clean(cell: String): String =
        cell.replace("*", "").replace("NOW PLAYING", "").replace("\uD83D\uDCFB", "").trim().trim('"').let { if (it == "\u2014" || it == "-") "" else it }

    /** The programme on now and those after it, as start instants; repeats of a show are joined. */
    fun upcoming(rows: List<List<String>>, now: Long, count: Int): List<Slot> {
        val week = ArrayList<Pair<Long, String>>()
        for (row in rows) {
            if (row.size < 8) continue
            val m = Regex("^(\\d{1,2}):(\\d{2})").find(row[0].trim()) ?: continue
            val minute = m.groupValues[1].toLong() * 60 + m.groupValues[2].toLong()
            for (d in 0..6) week.add((d * DAY + minute * 60_000L) to clean(row[d + 1]))
        }
        if (week.isEmpty()) return emptyList()
        week.sortBy { it.first }
        // 1 January 1970 was a Thursday, so Monday 00:00 GMT is three days earlier
        val monday = now - Math.floorMod(now + 3 * DAY, 7 * DAY)
        val all = (-1L..1L).flatMap { k -> week.map { Slot(monday + k * 7 * DAY + it.first, it.second) } }
        val out = ArrayList<Slot>()
        for (i in all.indices) {
            val s = all[i]
            if (i + 1 < all.size && all[i + 1].start <= now) continue
            if (s.show.isEmpty() || out.lastOrNull()?.show == s.show) continue
            out.add(s)
            if (out.size == count) break
        }
        return out
    }
}
