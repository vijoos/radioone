package com.radioechoes.app

/*
 * OTRCAT.com's free daily episodes: reading the little page that lists them. No Android classes are used here,
 * so it can be tested on a plain computer.
 */

/** Episodes from OTRCAT get ids in this band (below the recordings, above nothing else). */
const val OTRCAT_ID_BASE = -1_700_000_000

class OtrcatEpisode(
    val title: String,
    val series: String,
    /** The year it was first on the air, as OTRCAT gives it. */
    val year: String,
    /** The address of the MP3 file, which the player can play directly. */
    val mp3: String,
    val image: String
)

class OtrcatDay(val heading: String, val episodes: List<OtrcatEpisode>)

object OtrcatParse {
    private const val SITE = "https://www.otrcat.com"

    fun decode(s: String): String = s
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#039;", "'").replace("&#39;", "'")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
        .replace(Regex("\\s+"), " ").trim()

    private fun absolute(u: String): String = when {
        u.startsWith("http://") || u.startsWith("https://") -> u
        u.startsWith("//") -> "https:$u"
        u.startsWith("/") -> SITE + u
        else -> "$SITE/$u"
    }

    /** Reads the answer of `.../act/daily-downloads/?tab=...`: a heading and the day's episodes (normally five). */
    fun parse(html: String): OtrcatDay {
        val tags = Regex("<[^>]+>")
        val heading = Regex("class=\"fauxheader[^\"]*\">(.*?)</div>", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1)?.let { decode(it.replace(tags, "")) }.orEmpty()
        val out = ArrayList<OtrcatEpisode>()
        for (block in html.split("newrow row").drop(1)) {
            val mp3 = Regex("<audio[^>]*\\ssrc=\"([^\"]+)\"").find(block)?.groupValues?.get(1)?.trim().orEmpty()
            if (mp3.isEmpty() || !mp3.substringBefore('?').lowercase().endsWith(".mp3")) continue
            val title = Regex("<strong>(.*?)</strong>", RegexOption.DOT_MATCHES_ALL).find(block)?.groupValues?.get(1)
                ?.let { decode(it.replace(tags, "")) }.orEmpty()
            if (title.isEmpty()) continue
            val series = Regex("</strong>\\s*from\\s*<a[^>]*>(.*?)</a>", RegexOption.DOT_MATCHES_ALL).find(block)?.groupValues?.get(1)
                ?.let { decode(it.replace(tags, "")) }.orEmpty()
            val year = Regex("On the air in (\\d{4})").find(block)?.groupValues?.get(1).orEmpty()
            val image = Regex("<img[^>]*\\ssrc=\"([^\"]+)\"").find(block)?.groupValues?.get(1)?.let { absolute(it) }.orEmpty()
            out.add(OtrcatEpisode(title, series, year, absolute(mp3), image))
        }
        return OtrcatDay(heading, out)
    }
}

/** An OTRCAT free episode as something the player can play. */
fun OtrcatEpisode.asEpisode(): Episode = Episode(
    id = OTRCAT_ID_BASE - (mp3.hashCode() and 0xffff),
    title = title,
    series = series,
    date = year,
    url = mp3,
    art = image
)
