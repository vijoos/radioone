package com.radioechoes.app

/*
 * Live radio stations: reading the station list (a CSV file bundled with the app).
 * This file uses no Android classes, so it can be tested on a plain computer.
 */

/** Live stations get ids in this band. Website episodes are positive, Archive episodes sit between -1073741824 and -1. */
const val LIVE_ID_BASE = -1_500_000_000
const val LIVE_ID_MIN = -1_540_000_000
const val LIVE_ID_MAX = -1_500_000_000

class LiveStation(
    val title: String,
    /** Where it comes from, e.g. "Chicago, United States", or "Internet only". */
    val place: String,
    val tags: List<String>,
    val url: String,
    /** One of the app's genre artworks (see Art.KEYS). */
    val artGenre: String
) {
    /** The same address always gives the same id, so a station keeps its id when the list changes. */
    val id: Int get() = LIVE_ID_BASE - (url.hashCode() and 0x1ffffff)

    val isPlainHttp: Boolean get() = url.startsWith("http://")
}

object LiveParse {

    /** Reads CSV text (quotes, doubled quotes, Windows line ends and a leading byte-order mark are handled). */
    fun parseCsv(text0: String): List<List<String>> {
        val text = text0.removePrefix("\uFEFF")
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(ch)
                }
            } else if (ch == '"') {
                inQuotes = true
            } else if (ch == ',') {
                row.add(cell.toString())
                cell.setLength(0)
            } else if (ch == '\r') {
                // ignored: the line break that follows ends the row
            } else if (ch == '\n') {
                row.add(cell.toString())
                cell.setLength(0)
                rows.add(row)
                row = ArrayList()
            } else {
                cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row.add(cell.toString())
            rows.add(row)
        }
        return rows.filter { r -> r.any { it.isNotBlank() } }
    }

    /** Picks one of the app's genre artworks from a station's name and tags. */
    fun artGenreOf(title: String, tags: List<String>): String {
        val t = (title + " " + tags.joinToString(" ")).lowercase()
        fun has(vararg words: String) = words.any { t.contains(it) }
        return when {
            has("western", "gunsmoke") -> "Western"
            has("sci fi", "scifi", "sci-fi", "science fiction", "saturn") -> "SciFi"
            has("horror", "halloween", "creepy", "crypt", "suspense") -> "Thriller"
            has("detective", "crime", "sherlock", "noir") -> "Detective"
            has("mystery", "mistery") -> "Mystery"
            has("comedy") -> "Comedy"
            has("adventure") -> "Adventure"
            has("variety") -> "Variety"
            has("talk") -> "Talk"
            has("drama") -> "Drama"
            has("history") -> "Historical"
            has("big band", "swing", "jazz", "oldies", "standards", "nostalgia") -> "Variety"
            else -> "Miscellaneous"
        }
    }

    /**
     * Turns the CSV text into stations, sorted by name. Rows without a name or without an http(s) address are
     * skipped, and a station whose address was already listed is left out (the first one stays).
     */
    fun parse(text: String): List<LiveStation> {
        val rows = parseCsv(text)
        if (rows.size < 2) return emptyList()
        val head = rows[0].map { it.trim().lowercase() }
        val iTitle = head.indexOf("title")
        val iLoc = head.indexOf("location")
        val iCountry = head.indexOf("country")
        val iGenres = head.indexOf("genres")
        val iUrl = head.indexOf("stream_url")
        if (iTitle < 0 || iUrl < 0) return emptyList()
        val seen = HashSet<String>()
        val out = ArrayList<LiveStation>()
        for (r in rows.drop(1)) {
            fun cell(i: Int): String = if (i >= 0 && i < r.size) r[i].trim() else ""
            val title = cell(iTitle)
            val url = cell(iUrl)
            if (title.isEmpty() || !(url.startsWith("http://") || url.startsWith("https://"))) continue
            if (!seen.add(url.lowercase().trimEnd('/'))) continue
            val loc = cell(iLoc).takeUnless { it.isEmpty() || it.equals("Internet Only", true) }
            val country = cell(iCountry).takeUnless { it.isEmpty() || it.equals("Internet Only", true) }
            val place = listOfNotNull(loc, country).joinToString(", ").ifEmpty { "Internet only" }
            val tags = cell(iGenres).split('|').map { it.trim() }.filter { it.isNotEmpty() }
            out.add(LiveStation(title, place, tags, url, artGenreOf(title, tags)))
        }
        return out.sortedBy { it.title.lowercase() }
    }

    private val NOT_A_TITLE = setOf("unknown", "n/a", "no title", "untitled", "null", "live", "streaming", "advert", "advertisement")

    /**
     * What a live station says is playing (its stream title), tidied up. Returns "" when there is nothing useful:
     * empty, very short, a placeholder, or just the station's own name.
     */
    fun cleanNowPlaying(raw: String?, stationName: String): String {
        val t = raw.orEmpty().replace(Regex("\\s+"), " ").trim().trim('-', '–', '|', ' ')
        if (t.length < 3) return ""
        val low = t.lowercase()
        if (low == stationName.trim().lowercase() || low in NOT_A_TITLE) return ""
        return if (t.length > 120) t.take(120).trimEnd() + "…" else t
    }

    /** The genre words used by the stations, most common first, for the filter row. */
    fun tagCounts(list: List<LiveStation>): List<Pair<String, Int>> =
        list.flatMap { it.tags.distinct() }
            .groupingBy { it }.eachCount()
            .toList()
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
}
