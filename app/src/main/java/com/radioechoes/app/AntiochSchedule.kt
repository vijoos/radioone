package com.radioechoes.app

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/*
 * Reads the station's own "Recent & Upcoming" page (radio.macinmind.com/days.php), which lists every show and episode
 * with its start time in US Central time, and turns it into rows for the app. No Android classes here, so it can be
 * tested on a computer. The page layout was not visible to the author as raw HTML, so the reader works on the page's
 * text line by line and copes with a time and its text being in one cell or in two.
 */
object AntiochSchedule {
    /** One item on the air: when it starts, the hourly heading it sits under, and "Show - Episode". */
    data class Entry(val startMs: Long, val category: String, val text: String)

    /** Data older than this behind "now" is not trusted (the last item is then a stale leftover). */
    private const val MAX_AGE_MS = 2 * 60 * 60 * 1000L

    private val MONTHS = listOf("january", "february", "march", "april", "may", "june", "july", "august", "september", "october", "november", "december")
    private val DATE_LINE = Regex(
        "^(?:(?:Yesterday|Today|Tomorrow)\\s*,\\s*)?(?:Monday|Tuesday|Wednesday|Thursday|Friday|Saturday|Sunday)\\s*,\\s*" +
            "(January|February|March|April|May|June|July|August|September|October|November|December)\\s+(\\d{1,2})\\s*,\\s*(\\d{4})$",
        RegexOption.IGNORE_CASE
    )
    private val TIME_LINE = Regex("^(\\d{1,2}):(\\d{2})\\s*([AaPp])\\.?[Mm]\\.?\\s*(.*)$")
    private val HEADER_REST = Regex("^(?:-{2,}|[\\u2014\\u2013])\\s*(.*)$")
    private val LEAD_DASH = Regex("^[-\\u2013\\u2014]\\s+")
    private val BROADCAST_DATE = Regex("^[A-Za-z]{3,9},\\s*[A-Za-z]{3,9}\\.?\\s+\\d{1,2},\\s*\\d{4}\\s*:?\\s*")
    private val EPISODE_NO = Regex("^\\(\\d+(?:/\\d+)?\\)\\s*")

    /** "The Whistler - Sun, Dec 5, 1948: (339) Hired Alibi" becomes "The Whistler - Hired Alibi". */
    fun cleanTitle(raw: String): String {
        val t = raw.trim()
        val cut = t.indexOf(" - ")
        if (cut < 0) return t
        val show = t.substring(0, cut).trim()
        var rest = t.substring(cut + 3).trim()
        rest = BROADCAST_DATE.replace(rest, "")
        rest = EPISODE_NO.replace(rest, "").trim()
        return if (rest.isEmpty()) show else "$show - $rest"
    }

    private fun decode(s: String): String {
        var out = s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&apos;", "'").replace("&mdash;", "\u2014").replace("&ndash;", "\u2013")
            .replace("&rsquo;", "'").replace("&lsquo;", "'").replace("&ldquo;", "\"").replace("&rdquo;", "\"")
        out = Regex("&#x([0-9a-fA-F]+);").replace(out) { m -> m.groupValues[1].toInt(16).toChar().toString() }
        out = Regex("&#(\\d+);").replace(out) { m -> m.groupValues[1].toInt().toChar().toString() }
        return out
    }

    /** The page as plain text lines: tags removed, a new line at the end of each cell, row, paragraph or heading. */
    fun textLines(html: String): List<String> {
        var s = Regex("(?is)<(script|style)[^>]*>.*?</\\1>").replace(html, " ")
        s = Regex("(?i)<br\\s*/?>|</(tr|td|th|p|div|li|h[1-6]|table|ul|ol|section|article|header|footer)>").replace(s, "\n")
        s = Regex("(?s)<[^>]*>").replace(s, " ")
        s = decode(s)
        return s.split('\n').map { it.replace(Regex("[\\u00a0\\s]+"), " ").trim() }.filter { it.isNotEmpty() }
    }

    /** Every dated, timed item on the page, in the order found (US Central times). */
    fun parse(html: String, zone: ZoneId = ZoneId.of(AntiochCore.STATION_ZONE)): List<Entry> {
        val lines = textLines(html)
        val out = ArrayList<Entry>()
        var date: LocalDate? = null
        var category = ""
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            i++
            val d = DATE_LINE.find(line)
            if (d != null) {
                val month = MONTHS.indexOf(d.groupValues[1].lowercase()) + 1
                date = LocalDate.of(d.groupValues[3].toInt(), month, d.groupValues[2].toInt())
                category = ""
                continue
            }
            val t = TIME_LINE.find(line) ?: continue
            var rest = t.groupValues[4].trim()
            // The text may sit in the next cell.
            if ((rest.isEmpty() || HEADER_REST.matches(rest) && HEADER_REST.find(rest)!!.groupValues[1].isEmpty()) &&
                i < lines.size && TIME_LINE.find(lines[i]) == null && DATE_LINE.find(lines[i]) == null
            ) {
                rest = (rest + " " + lines[i]).trim()
                i++
            }
            val day = date ?: continue
            var h = t.groupValues[1].toInt() % 12
            if (t.groupValues[3].equals("p", ignoreCase = true)) h += 12
            val minute = t.groupValues[2].toInt()
            val header = HEADER_REST.find(rest)
            if (header != null) {
                category = header.groupValues[1].trim()
                continue
            }
            val text = cleanTitle(LEAD_DASH.replace(rest, ""))
            if (text.isEmpty()) continue
            val cat = category.ifEmpty { AntiochCore.SLOTS.lastOrNull { it.hour < h || it.hour == h && it.minute <= minute }?.name ?: "" }
            val start = ZonedDateTime.of(day.year, day.monthValue, day.dayOfMonth, h, minute, 0, 0, zone).toInstant().toEpochMilli()
            out.add(Entry(start, cat, text))
        }
        return out
    }

    /**
     * Up to [count] rows from the item on the air at [nowMs] onwards, with Indian start times, written
     * "Show - Episode (hourly heading)". Empty when the data does not cover this moment, so the caller can fall back
     * to the hourly table.
     */
    fun rows(entries: List<Entry>, nowMs: Long, count: Int, showZone: ZoneId = ZoneId.of(AntiochCore.SHOW_ZONE)): List<AntiochCore.Row> {
        val sorted = entries.sortedBy { it.startMs }.distinctBy { it.startMs }
        val first = sorted.indexOfLast { it.startMs <= nowMs }
        if (first < 0 || nowMs - sorted[first].startMs > MAX_AGE_MS) return emptyList()
        val out = ArrayList<AntiochCore.Row>()
        var i = first
        while (out.size < count && i < sorted.size) {
            val e = sorted[i]
            val end = if (i + 1 < sorted.size) sorted[i + 1].startMs else e.startMs + 30 * 60 * 1000L
            val name = if (e.category.isEmpty()) e.text else e.text + " (" + e.category + ")"
            out.add(AntiochCore.Row(e.startMs, end, name, AntiochCore.timeText(e.startMs, nowMs, showZone), onNow = i == first, title = e.text))
            i++
        }
        return out
    }
}
