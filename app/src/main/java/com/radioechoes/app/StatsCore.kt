package com.radioechoes.app

/** Sums for the "My listening" page. */
object StatsCore {
    fun recent(seconds: Map<String, Long>, lastAt: (String) -> Long, count: Int): List<Pair<String, Long>> =
        seconds.keys.sortedWith(compareByDescending<String> { lastAt(it) }.thenBy { it })
            .take(count).map { it to seconds.getValue(it) }

    fun time(seconds: Long): String {
        val minutes = seconds / 60
        return if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"
    }
}
