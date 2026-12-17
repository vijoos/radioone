package com.radioechoes.app

/* Bookmarks: a saved moment in an episode. No Android classes here, so it can be tested on a computer. */

class Bookmark(val ep: Episode, val posMs: Long, val atMs: Long)

object BookmarkCore {
    const val MAX = 200

    /** "12:34", or "1:02:03" past the hour. */
    fun label(posMs: Long): String {
        val s = (posMs.coerceAtLeast(0) / 1000).toInt()
        return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
    }

    /**
     * Adds a bookmark at the front. A bookmark within five seconds of an existing one in the same episode replaces it
     * (so a double tap does not save twice). Never more than [MAX].
     */
    fun add(list: List<Bookmark>, ep: Episode, posMs: Long, nowMs: Long): List<Bookmark> {
        val rest = list.filterNot { it.ep.id == ep.id && Math.abs(it.posMs - posMs) < 5_000 }
        return (listOf(Bookmark(ep, posMs, nowMs)) + rest).take(MAX)
    }

    fun remove(list: List<Bookmark>, b: Bookmark): List<Bookmark> = list.filterNot { it === b }

    /** [incoming] bookmarks that are not already in [have] (same episode, within five seconds). */
    fun missing(have: List<Bookmark>, incoming: List<Bookmark>): List<Bookmark> =
        incoming.filter { n -> have.none { it.ep.id == n.ep.id && Math.abs(it.posMs - n.posMs) < 5_000 } }
}
