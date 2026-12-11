package com.radioechoes.app

import java.time.LocalDate

/*
 * Seasonal cards on Home (Christmas in December, Halloween in October).
 * No Android classes here, so it can be tested on a plain computer.
 */

class SeasonInfo(
    val key: String,
    val title: String,
    val tagline: String,
    /** What to look for on RadioEchoes. */
    val search: String,
    /** A live station belongs to the season when its name or genre words contain one of these. */
    val words: List<String>
)

object Seasons {
    val christmas = SeasonInfo(
        "christmas", "Christmas on the radio",
        "Holiday shows from the golden age of radio, and the stations playing them now.",
        "Christmas", listOf("christmas", "xmas", "holiday")
    )
    val halloween = SeasonInfo(
        "halloween", "Halloween on the radio",
        "Horror, suspense and things that go bump in the night.",
        "Halloween", listOf("halloween", "horror", "creepy", "spook", "suspense")
    )

    /** The season to show on this date: Christmas from 1 December to 6 January, Halloween from 1 October to 2 November. */
    fun on(date: LocalDate): SeasonInfo? {
        val m = date.monthValue
        val d = date.dayOfMonth
        return when {
            m == 12 || (m == 1 && d <= 6) -> christmas
            m == 10 || (m == 11 && d <= 2) -> halloween
            else -> null
        }
    }

    fun byKey(key: String): SeasonInfo? = listOf(christmas, halloween).firstOrNull { it.key == key }

    /** The live stations that fit a season. */
    fun stationsFor(season: SeasonInfo, all: List<LiveStation>): List<LiveStation> =
        all.filter { s ->
            val text = s.title + " " + s.tags.joinToString(" ")
            season.words.any { w -> text.contains(w, ignoreCase = true) }
        }
}
