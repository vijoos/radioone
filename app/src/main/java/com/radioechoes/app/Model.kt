package com.radioechoes.app

data class Episode(
    val id: Int,
    val title: String,
    val series: String = "",
    val date: String = "",
    val duration: String = "",
    val size: String = "",
    val genre: String = "",
    val url: String = "",
    /** Other places this same episode can be played from; tried in order if the first one fails. */
    val alts: List<String> = emptyList(),
    /** An image address (from the Internet Archive) when the show has a real cover; otherwise the genre artwork is used. */
    val art: String = ""
) {
    /**
     * The same show on the same broadcast date (or with the same title when the date is not fully known)
     * is the same episode, whichever website it came from.
     */
    fun matchKey(): String {
        fun norm(s: String) = s.lowercase().replace("theatre", "theater")
            .replace(Regex("^the "), "").replace(Regex("[^a-z0-9]+"), "")
        val fullDate = Regex("^\\d{4}\\.\\d{2}\\.\\d{2}$").matches(date)
        return norm(series) + "|" + (if (fullDate) date else norm(title))
    }

    /** True for a live radio station rather than a recorded episode (live stations have ids in their own band). */
    val isLive: Boolean get() = id in LIVE_ID_MIN..LIVE_ID_MAX

    fun subtitle(withSeries: Boolean = true): String =
        listOf(if (withSeries) series else "", fmtAired(date), shortLength())
            .filter { it.isNotBlank() }
            .joinToString(" · ")

    fun shortLength(): String {
        val s = sec()
        return when {
            s <= 0 -> duration
            s < 3600 -> "${(s + 30) / 60} min"
            else -> "${s / 3600} h ${(s % 3600 + 30) / 60} min"
        }
    }
}

data class SeriesItem(val name: String, val count: String = "")

data class LinkItem(val key: String, val label: String)

data class Page(val episodes: List<Episode>, val series: List<SeriesItem>, val pages: Int = 1, val total: Int = 0)

data class DownloadEntry(val ep: Episode, val dmId: Long, val path: String, val done: Boolean = false)

data class PlayInfo(val ep: Episode, val mp3: String)

data class Playlist(val name: String, val eps: List<Episode>)
