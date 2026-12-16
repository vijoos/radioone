package com.radioechoes.app

import java.time.LocalDate

/*
 * The thinking behind the Home page: which shows go on the Cover Wall, which genre to nudge you towards, and the
 * greeting and colour for the time of day. No Android classes here, so it can be tested on a computer.
 */

class WallShow(val name: String, val genre: String, val hasCover: Boolean)

object WallCore {
    private fun simple(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "")

    /** The same wall all day, and a new one each day (or each time the shuffle button is used). */
    fun seed(epochDay: Long, reshuffles: Int): Long = epochDay * 31L + reshuffles

    /**
     * Up to [limit] different shows for the wall, in a random order that depends only on [seed].
     * Shows with a real cover come first; shows with only genre artwork fill the gaps (at most a quarter of the wall
     * when there are plenty of covers).
     */
    fun choose(all: List<WallShow>, seed: Long, limit: Int): List<WallShow> {
        val seen = HashSet<String>()
        val unique = all.filter { it.name.isNotBlank() && seen.add(simple(it.name)) }
        val r = java.util.Random(seed)
        val covered = unique.filter { it.hasCover }.shuffled(r).take(limit)
        val plain = unique.filter { !it.hasCover }.shuffled(r)
        val need = limit - covered.size
        val allowPlain = if (covered.size >= limit / 2) minOf(need, limit / 4) else need
        return (covered + plain.take(maxOf(0, allowPlain))).shuffled(r)
    }

    /** Deals the shows round and round into [rowCount] rows, so no show is in two rows. */
    fun rows(tiles: List<WallShow>, rowCount: Int): List<List<WallShow>> =
        List(rowCount) { r -> tiles.filterIndexed { i, _ -> i % rowCount == r } }
}

class Nudge(val genre: String, val heard: Int)

object NudgeCore {
    /** The main genres the nudge chooses from. */
    val GENRES = listOf("Comedy", "Drama", "Detective", "Mystery", "Thriller", "SciFi", "Western", "Adventure", "Variety", "Historical")

    fun label(genre: String): String = when (genre) {
        "SciFi" -> "Sci-Fi"
        else -> genre
    }

    /**
     * The genre you have heard least (never heard first). When several are tied the day of the year decides which one,
     * so the suggestion changes from day to day but stays put during a day. [heard] counts episodes by genre.
     */
    fun pick(heard: Map<String, Int>, dayOfYear: Int): Nudge? {
        val counts = GENRES.map { it to (heard[it] ?: 0) }
        val least = counts.minOf { it.second }
        val tied = counts.filter { it.second == least }
        val g = tied[Math.floorMod(dayOfYear, tied.size)]
        return Nudge(g.first, g.second)
    }

    fun headline(n: Nudge): String = when (n.heard) {
        0 -> "You haven't heard any ${label(n.genre)} yet."
        1 -> "Only one ${label(n.genre)} show so far."
        else -> "Only ${n.heard} ${label(n.genre)} shows so far."
    }
}

class Mood(val greeting: String, val tint: Long, val badge: String)

object AtmosphereCore {
    /** A greeting and a soft colour for the hour, plus a small seasonal sign in December and October. */
    fun of(hour: Int, date: LocalDate): Mood {
        val badge = when (Seasons.on(date)?.key) {
            "christmas" -> "❄️"
            "halloween" -> "🎃"
            else -> ""
        }
        return when (hour) {
            in 5..11 -> Mood("Good morning", 0xFFF2B84B, badge)
            in 12..16 -> Mood("Good afternoon", 0xFF4FB3BF, badge)
            in 17..20 -> Mood("Good evening", 0xFF9575CD, badge)
            in 21..23 -> Mood("Good night", 0xFF5C6BC0, badge)
            else -> Mood("Still up?", 0xFF3F51B5, badge)
        }
    }
}
