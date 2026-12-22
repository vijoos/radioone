package com.radioechoes.app

import java.time.Instant
import java.time.ZoneId

/*
 * Turning a programme line ("record this episode") into a one-time scheduled recording, and keeping the schedule list tidy.
 * No Android classes here, so it can be tested on a computer.
 */
object RecordPlan {
    /** Start this long before the programme says, and stop this long after it ends, because stream timing can drift. */
    const val EARLY_MS = 60_000L
    const val LATE_MINUTES = 1
    /** A recording asked for while the show is already on starts this soon from now. */
    const val SOON_MS = 5_000L

    /** When to record: the exact start, the clock time (for the list) and the length in minutes. */
    class Plan(val onceAtMs: Long, val hour: Int, val minute: Int, val minutes: Int)

    fun forRow(startMs: Long, endMs: Long, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Plan {
        val early = startMs - EARLY_MS
        val begin = if (early > nowMs + SOON_MS) early else nowMs + SOON_MS
        val minutes = (Math.ceil((endMs - begin) / 60_000.0).toInt() + LATE_MINUTES)
        val local = Instant.ofEpochMilli(begin).atZone(zone)
        return Plan(begin, local.hour, local.minute, ScheduleCore.clampMinutes(minutes))
    }

    /** True when the same one-time recording (same station and name) is already waiting. */
    fun alreadyHas(list: List<RecSchedule>, title: String, url: String, nowMs: Long): Boolean =
        list.any { it.days == 0 && it.enabled && it.onceAtMs > nowMs && it.url == url && it.title == title }

    /** One-time recordings that have already happened (or been switched off): safe to drop to make room. */
    fun finishedIds(list: List<RecSchedule>, nowMs: Long): List<Int> =
        list.filter { it.days == 0 && (!it.enabled || it.onceAtMs <= nowMs) }.map { it.id }
}

/*
 * Tidying saved recordings: which files to remove under the chosen rule. Favourites and playlist items are never removed,
 * and neither is anything saved in the last quarter of an hour (it may still be being written).
 */
object TidyCore {
    val LABELS = listOf("Keep all", "Newest 10", "Newest 25", "30 days")
    const val FRESH_MS = 15 * 60 * 1000L
    private const val DAY_MS = 24 * 60 * 60 * 1000L

    class Item(val name: String, val modifiedMs: Long, val keep: Boolean)

    /** The rule as (most recordings to keep, days to keep); 0 means no limit of that kind. */
    fun limitsFor(index: Int): Pair<Int, Int> = when (index) {
        1 -> 10 to 0
        2 -> 25 to 0
        3 -> 0 to 30
        else -> 0 to 0
    }

    /** The file names to delete. */
    fun toDelete(items: List<Item>, index: Int, nowMs: Long): List<String> {
        val (maxCount, maxDays) = limitsFor(index)
        if (maxCount == 0 && maxDays == 0) return emptyList()
        val newestFirst = items.sortedByDescending { it.modifiedMs }
        val out = LinkedHashSet<String>()
        newestFirst.forEachIndexed { i, it ->
            if (it.keep || nowMs - it.modifiedMs < FRESH_MS) return@forEachIndexed
            if (maxCount > 0 && i >= maxCount) out.add(it.name)
            if (maxDays > 0 && nowMs - it.modifiedMs > maxDays * DAY_MS) out.add(it.name)
        }
        return out.toList()
    }
}

/* Where to carry on in a series. */
object SeriesCore {
    /**
     * The position of the episode to continue with, in the order the list is shown: the first one not yet heard after the
     * furthest one that was heard. Null when nothing has been heard yet, or nothing unheard follows (the usual "Play all"
     * covers those cases).
     */
    fun continueIndex(ids: List<Int>, played: Set<Int>): Int? {
        val last = ids.indexOfLast { it in played }
        if (last < 0) return null
        for (i in last + 1 until ids.size) if (ids[i] !in played) return i
        return null
    }
}
