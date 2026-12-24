package com.radioechoes.app

import java.time.LocalDate

/** Radio Spirits' free daily show "When Radio Was": file addresses and show names. Pure logic. */
object WrwCore {
    const val SERIES = "When Radio Was"
    const val SITE = "http://www.whenradiowas.com"
    const val PAST = "https://www.radiospirits.com/onradio/wrw_past.asp?source=wrw&pcode=WRW2008"
    const val FUTURE = "https://www.radiospirits.com/onradio/wrw_future.asp?source=wrw&pcode=WRW2008"

    private fun two(n: Int) = n.toString().padStart(2, '0')
    fun url(d: LocalDate) = "http://www.radiospirits.com/wrwshows/wrw_" + two(d.monthValue) + "_" + two(d.dayOfMonth) + "_" + two(d.year % 100) + ".mp3"
    fun id(d: LocalDate) = 1_900_000_000 + (d.year % 100) * 10_000 + d.monthValue * 100 + d.dayOfMonth
    fun isWrw(url: String) = url.contains("radiospirits.com/wrwshows/")

    private val GENRES = mapOf(
        "Comedy" to "abbott costello skelton abner burns benny carson fibber gildersleeve brooks harris allen riley blondie aldrich bergen duffy",
        "Detective" to "dollar marlowe calledx spade boston shadow dragnet mrkeen nickcarter thinman",
        "Thriller" to "suspense lightsout innersanctum whistler escape mysterious",
        "Western" to "gunsmoke loneranger haveguns ciscokid fortlaramie sixshooter",
        "SciFi" to "xminus dimension 2000plus",
        "Adventure" to "superman chandu greenhornet sergeantpreston",
        "Drama" to "mayorofthetown widder thisismybest lux playhouse cavalcade"
    )

    /** A genre for a show's picture; blank when the show is not one we know. */
    fun genreOf(show: String): String {
        val k = show.lowercase().filter { it.isLetterOrDigit() }
        return GENRES.entries.firstOrNull { (_, words) -> words.split(' ').any { it in k } }?.key.orEmpty()
    }

    private val DAY = Regex("(?:Mon|Tues|Wednes|Thurs|Fri|Satur|Sun)day (\\d\\d-\\d\\d)")

    /** Show names by "MM-DD", from the past or upcoming page. */
    fun parse(html: String): Map<String, List<String>> {
        val segs = html.replace(Regex("(?s)<!--.*?-->"), "").replace(Regex("<[^>]+>"), "|").replace("&nbsp;", " ").replace("&amp;", "&")
            .split("|").map { it.replace(Regex("\\s+"), " ").trim() }.filter { it.isNotEmpty() }
        val out = LinkedHashMap<String, ArrayList<String>>()
        var day = ""
        segs.forEachIndexed { i, s ->
            val m = DAY.matchEntire(s)
            if (m != null) day = m.groupValues[1]
            else if (day.isNotEmpty() && i > 1 && s.startsWith("Original")) {
                // past page: show, "Originally broadcast"; upcoming page: show, episode, "Original Air Date"
                val show = segs[if (s.startsWith("Originally")) i - 1 else i - 2]
                out.getOrPut(day) { ArrayList() }.add(show.trim('"'))
            }
        }
        return out
    }
}
