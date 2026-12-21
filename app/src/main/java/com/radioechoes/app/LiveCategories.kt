package com.radioechoes.app

/*
 * Smarter categories for the Live radio list. The station list's own genre tags are loose (55 of 97 just say
 * "Old Time Radio"), so each station is placed from its name and tags. A station can belong to more than one
 * category; stations that fit none are "General OTR". No Android classes here, so it can be tested on a computer.
 */
object LiveCategories {
    const val GENERAL = "General OTR"

    /** The pills, in the order they are shown (a pill appears only when at least two stations fit it). */
    val ORDER = listOf(
        "Music", "Drama & Mystery", "Comedy", "Horror & Thriller", "Western",
        "Sci-Fi & Adventure", "Christmas", "News & Talk", GENERAL
    )

    private val HORROR = Regex("horror|halloween|creep|crypt|scary|thriller|terrible|weird|suspense|haunt|inner sanctum|lights out|ghost|nightmare|strange")
    private val WESTERN = Regex("western|gunsmoke|wild west|cowboy|frontier|texas ranger")
    private val COMEDY = Regex("comed|britcom|laugh|fibber|funny")
    private val SCIFI = Regex("sci fi|scifi|sci-fi|science fiction|saturn|adventure|space|tomorrow")
    private val DRAMA = Regex("drama|mystery|mistery|detective|crime|noir|theat|playhouse|sherlock")
    private val XMAS = Regex("christmas|xmas")
    private val TALK = Regex("\\btalk\\b|news|history")
    private val MUSIC_STRONG = Regex("big band|swing|jazz|standards|classical|\\bmusic\\b|spinning|nostalgia lane")
    private val MUSIC_WEAK = Regex("oldies|nostalgia|\\b40s\\b|1940s")
    private val OTR_TITLE = Regex("old time|otr")

    /** The categories (from [ORDER], without [GENERAL]) that a station with this name and tags belongs to. */
    fun of(title: String, tags: List<String>): List<String> {
        val ti = title.lowercase()
        val t = ti + " " + tags.joinToString(" ").lowercase()
        val horror = HORROR.containsMatchIn(t)
        val western = WESTERN.containsMatchIn(t)
        val comedy = COMEDY.containsMatchIn(t)
        val scifi = SCIFI.containsMatchIn(t)
        val drama = DRAMA.containsMatchIn(t)
        val story = horror || western || comedy || scifi || drama
        val weak = MUSIC_WEAK.containsMatchIn(t)
        val otr = OTR_TITLE.containsMatchIn(ti)
        var music = (MUSIC_STRONG.containsMatchIn(t) && !(story && otr)) || (weak && !story && !otr)
        // The tag "Oldies Music" alone does not make a station a music station (several drama and comedy stations carry it).
        if (tags.any { it.contains("oldies music", ignoreCase = true) }) {
            val rest = ti + " " + tags.filter { !it.contains("oldies music", ignoreCase = true) }.joinToString(" ").lowercase()
            if (!MUSIC_STRONG.containsMatchIn(rest)) music = weak && !story && !otr
        }
        val out = ArrayList<String>()
        if (music) out.add("Music")
        if (drama) out.add("Drama & Mystery")
        if (comedy) out.add("Comedy")
        if (horror) out.add("Horror & Thriller")
        if (western) out.add("Western")
        if (scifi) out.add("Sci-Fi & Adventure")
        if (XMAS.containsMatchIn(t)) out.add("Christmas")
        if (TALK.containsMatchIn(t)) out.add("News & Talk")
        return out
    }

    /** True when [s] belongs to the category [cat] (use [GENERAL] for stations that fit none of the others). */
    fun matches(s: LiveStation, cat: String): Boolean {
        val c = of(s.title, s.tags)
        return if (cat == GENERAL) c.isEmpty() else cat in c
    }

    /** The pills to show for this list of stations, in [ORDER], each with at least two stations. */
    fun pills(list: List<LiveStation>): List<String> =
        ORDER.filter { cat -> list.count { matches(it, cat) } >= 2 }
}
