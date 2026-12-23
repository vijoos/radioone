package com.radioechoes.app

import org.json.JSONArray
import java.time.Instant
import java.time.ZoneId

/*
 * Show names, "follow a show" on the Antioch station, and the programme guide screen. No Android classes here, so it can be tested
 * on a computer.
 */
object ShowName {
    /** "The Whistler - Hired Alibi" gives "The Whistler". */
    fun showOf(text: String): String {
        val i = text.indexOf(" - ")
        return (if (i < 0) text else text.substring(0, i)).trim()
    }

    /** A name reduced to letters and digits, so "The Whistler" and "the whistler!" match. */
    fun key(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }

    /**
     * What the magnifier in Now Playing searches for. An episode: its series, else its title. A live station: the show part of
     * [liveText] (the Antioch show on now, or the stream's own "now playing" text); blank when there is nothing to search for.
     */
    fun searchFor(isLive: Boolean, series: String, title: String, liveText: String): String =
        if (isLive) showOf(liveText) else series.trim().ifBlank { title.trim() }

    /** The magnifier's searches, best first: show and episode, episode alone, show alone. */
    /** Drops dates, episode numbers and words like "Episode" or "Part", keeping the words. */
    fun wordsOnly(s: String): String = s.split(' ', '_')
        .filter { w -> w.none { it.isDigit() } && w.lowercase().trim { !it.isLetter() } !in setOf("", "ep", "eps", "episode", "part", "pt", "no") }
        .joinToString(" ") { it.trim('(', ')', '[', ']', ':', ',', '-', '#', '.') }

    /** The magnifier's searches, best first. */
    fun queries(isLive: Boolean, series: String, title: String, liveText: String): List<String> {
        var show = if (isLive) showOf(liveText) else series.trim()
        var episode = if (isLive) liveText.substringAfter(" - ", "").trim() else title.trim()
        if (show == WrwCore.SERIES) { show = title.substringBefore(" / ").trim(); episode = "" }
        if (show.isNotEmpty() && episode.startsWith(show, ignoreCase = true)) episode = episode.drop(show.length).trim(' ', '-', ':')
        val both = if (show.isEmpty() || episode.isEmpty()) "" else "$show $episode"
        return listOf(both, episode, show).map { wordsOnly(it) }.filter { it.isNotBlank() }.distinct()
    }
}

object FollowCore {
    const val NOTIFY = 0
    const val RECORD = 1
    const val BOTH = 2

    fun notifies(mode: Int) = mode != RECORD
    fun records(mode: Int) = mode != NOTIFY
    fun modeFor(notify: Boolean, record: Boolean): Int? = if (notify && record) BOTH else if (notify) NOTIFY else if (record) RECORD else null
    fun doneKey(mode: Int, k: String) = (if (mode == RECORD) "R:" else "N:") + k

    /** A plain key is from 4.1: it was a reminder if one is still waiting for it, else treated as handled both ways. */
    fun isDone(mode: Int, k: String, done: Set<String>, armed: Set<String>) =
        doneKey(mode, k) in done || (k in done && (mode == NOTIFY || k !in armed))

    class Follow(val show: String, val mode: Int)

    /** An upcoming airing of a followed show that has not been dealt with yet. */
    class Hit(val follow: Follow, val entry: AntiochSchedule.Entry, val epKey: String, val endMs: Long)

    private const val MIN_LEAD_MS = 90_000L
    private const val REMIND_BEFORE_MS = 120_000L
    private const val MAX_DONE = 300

    fun encode(list: List<Follow>): String {
        val a = JSONArray()
        list.forEach { a.put(it.mode.toString() + "|" + it.show) }
        return a.toString()
    }

    fun decode(text: String): List<Follow> = try {
        val a = JSONArray(text)
        (0 until a.length()).mapNotNull {
            val s = a.getString(it)
            val bar = s.indexOf('|')
            if (bar < 1 || bar == s.length - 1) null
            else Follow(s.substring(bar + 1), s.substring(0, bar).toIntOrNull()?.takeIf { it in NOTIFY..BOTH } ?: NOTIFY)
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun modeOf(list: List<Follow>, show: String): Int? = list.firstOrNull { ShowName.key(it.show) == ShowName.key(show) }?.mode

    /** Follows the show (or changes how it is followed). */
    fun upsert(list: List<Follow>, show: String, mode: Int): List<Follow> =
        list.filter { ShowName.key(it.show) != ShowName.key(show) } + Follow(show.trim(), mode)

    fun remove(list: List<Follow>, show: String): List<Follow> = list.filter { ShowName.key(it.show) != ShowName.key(show) }

    fun merge(current: List<Follow>, incoming: List<Follow>): List<Follow> =
        current + incoming.filter { n -> current.none { ShowName.key(it.show) == ShowName.key(n.show) } }.distinctBy { ShowName.key(it.show) }

    /** Identifies an episode ("show - episode" letters only), so a repeat of it in a later slot is the same episode. */
    fun epKey(text: String): String = ShowName.key(text)

    /**
     * The upcoming airings of followed shows still to be dealt with: later than "now" by a short lead time, not an episode already
     * handled ([done]) and each episode only once (a repeat in a "Replay" slot is skipped), in time order.
     */
    fun hits(entries: List<AntiochSchedule.Entry>, follows: List<Follow>, nowMs: Long, done: Set<String>, armed: Set<String> = emptySet()): List<Hit> {
        val sorted = entries.sortedBy { it.startMs }.distinctBy { it.startMs }
        val seen = HashSet<String>()
        val out = ArrayList<Hit>()
        sorted.forEachIndexed { i, e ->
            if (e.startMs <= nowMs + MIN_LEAD_MS) return@forEachIndexed
            val f = follows.firstOrNull { ShowName.key(it.show) == ShowName.key(ShowName.showOf(e.text)) } ?: return@forEachIndexed
            val k = epKey(e.text)
            val pending = (notifies(f.mode) && !isDone(NOTIFY, k, done, armed)) || (records(f.mode) && !isDone(RECORD, k, done, armed))
            if (!pending || !seen.add(k)) return@forEachIndexed
            val end = if (i + 1 < sorted.size) sorted[i + 1].startMs else e.startMs + 30 * 60_000L
            out.add(Hit(f, e, k, end))
        }
        return out
    }

    /** When to ring a reminder for a show starting at [startMs]: two minutes before, or at once when that is already past. */
    fun reminderAt(startMs: Long, nowMs: Long): Long = maxOf(nowMs + 5_000L, startMs - REMIND_BEFORE_MS)

    /** Keeps the list of handled episodes from growing for ever (newest at the end). */
    fun trimDone(list: List<String>): List<String> = if (list.size <= MAX_DONE) list else list.takeLast(MAX_DONE)
}

object GuideCore {
    class Row(val startMs: Long, val endMs: Long, val timeText: String, val show: String, val text: String, val category: String, val onNow: Boolean)
    class Day(val label: String, val rows: List<Row>)

    private val WEEKDAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    /**
     * What is on from the item on the air now onwards, grouped by Indian day, optionally only items whose name or hourly heading contains
     * [filter]. Empty when the data does not cover this moment.
     */
    fun days(entries: List<AntiochSchedule.Entry>, nowMs: Long, filter: String, showZone: ZoneId = ZoneId.of(AntiochCore.SHOW_ZONE)): List<Day> {
        val sorted = entries.sortedBy { it.startMs }.distinctBy { it.startMs }
        val first = sorted.indexOfLast { it.startMs <= nowMs }
        if (first < 0 || nowMs - sorted[first].startMs > 2 * 60 * 60 * 1000L) return emptyList()
        val today = Instant.ofEpochMilli(nowMs).atZone(showZone).toLocalDate()
        val f = filter.trim()
        val days = LinkedHashMap<java.time.LocalDate, ArrayList<Row>>()
        for (i in first until sorted.size) {
            val e = sorted[i]
            if (f.isNotEmpty() && !e.text.contains(f, ignoreCase = true) && !e.category.contains(f, ignoreCase = true)) continue
            val end = if (i + 1 < sorted.size) sorted[i + 1].startMs else e.startMs + 30 * 60_000L
            val local = Instant.ofEpochMilli(e.startMs).atZone(showZone)
            days.getOrPut(local.toLocalDate()) { ArrayList() }
                .add(Row(e.startMs, end, AntiochCore.clock(local.hour, local.minute), ShowName.showOf(e.text), e.text, e.category, i == first))
        }
        return days.map { (d, rows) ->
            val diff = java.time.temporal.ChronoUnit.DAYS.between(today, d)
            val label = when (diff) {
                0L -> "Today"
                1L -> "Tomorrow"
                else -> WEEKDAYS[d.dayOfWeek.value - 1] + " " + d.dayOfMonth + " " + MONTHS[d.monthValue - 1]
            }
            Day(label, rows)
        }
    }
}
