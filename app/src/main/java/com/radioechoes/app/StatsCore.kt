package com.radioechoes.app

/** Sums for the "My listening" page. */
object StatsCore {
    fun top(seconds: Map<String, Long>, count: Int): List<Pair<String, Long>> =
        seconds.entries.sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
            .take(count).map { it.key to it.value }

    fun time(seconds: Long): String {
        val minutes = seconds / 60
        return if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"
    }
}
