package com.radioechoes.app

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** Combines a channel's Internet Archive episodes with the same shows from RadioEchoes. */
object SiteMerge {
    fun norm(s: String): String = s.lowercase().replace("&", "and").replace("theatre", "theater")
        .replace(Regex("^the "), "").replace(Regex("[^a-z0-9]+"), "")

    private fun count(s: SeriesItem) = s.count.replace(",", "").toIntOrNull() ?: 0

    /** Finds the website's name for a show: an exact match first, then names that start with or contain ours. */
    fun pickSeries(index: List<SeriesItem>, candidates: List<String>): String? {
        for (c in candidates) {
            val t = norm(c)
            if (t.isEmpty()) continue
            index.firstOrNull { norm(it.name) == t }?.let { return it.name }
        }
        for (c in candidates) {
            val t = norm(c)
            if (t.length < 4) continue
            index.filter { val n = norm(it.name); n.startsWith(t) || (n.length >= 5 && t.startsWith(n)) }
                .maxByOrNull { count(it) }?.let { return it.name }
        }
        for (c in candidates) {
            val t = norm(c)
            if (t.length < 8) continue
            index.filter { norm(it.name).contains(t) }.maxByOrNull { count(it) }?.let { return it.name }
        }
        return null
    }

    private val FULL_DATE = Regex("^\\d{4}\\.\\d{2}\\.\\d{2}$")

    private fun isJunkTitle(t: String) =
        t.isBlank() || t == "Untitled episode" || t.length > 70 || Regex("^[0-9a-fA-F]{12,}$").matches(t)

    /**
     * Archive episodes stay in order. A website episode that is the same show on the same date (or with the same
     * title) is folded into it as a second place to play from; the rest are added as new episodes.
     */
    fun merge(archive: List<Episode>, site: List<Episode>, preferSite: Boolean): List<Episode> {
        val out = ArrayList<Episode>(archive)
        val byDate = HashMap<String, Int>()
        val byTitle = HashMap<String, Int>()
        fun register(i: Int) {
            val e = out[i]
            val sk = norm(e.series)
            if (FULL_DATE.matches(e.date)) byDate.putIfAbsent(sk + "|" + e.date, i)
            if (!isJunkTitle(e.title)) byTitle.putIfAbsent(sk + "|" + norm(e.title), i)
        }
        for (i in out.indices) register(i)
        for (s in site) {
            val sk = norm(s.series)
            val hit = (if (FULL_DATE.matches(s.date)) byDate[sk + "|" + s.date] else null)
                ?: byTitle[sk + "|" + norm(s.title)]
            if (hit != null) {
                out[hit] = combine(out[hit], s, preferSite)
                register(hit)
            } else {
                out.add(s)
                register(out.lastIndex)
            }
        }
        return out
    }

    private fun uriOf(e: Episode) = if (e.url.isNotBlank()) e.url else "re://episode/${e.id}"

    private fun combine(a: Episode, s: Episode, preferSite: Boolean): Episode {
        val primary = if (preferSite) s else a
        val other = if (preferSite) a else s
        val title = if (isJunkTitle(primary.title) && !isJunkTitle(other.title)) other.title else primary.title
        val date = listOf(primary.date, other.date).firstOrNull { FULL_DATE.matches(it) } ?: primary.date.ifBlank { other.date }
        return Episode(
            primary.id, title, primary.series, date,
            primary.duration.ifBlank { other.duration }, primary.size.ifBlank { other.size },
            primary.genre.ifBlank { other.genre }, primary.url,
            (primary.alts + uriOf(other)).distinct()
        )
    }

    private var indexCache: List<SeriesItem>? = null

    /** Every series on the website (from the 21 genre lists), so our show names can be matched without searching. */
    suspend fun siteIndex(): List<SeriesItem> {
        indexCache?.let { return it }
        val out = LinkedHashMap<String, SeriesItem>()
        for (g in Site.loadGenres()) {
            try {
                for (s in Site.loadGenreSeries(g.key).series) out.putIfAbsent(s.name, s)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) { }
            delay(100)
        }
        return out.values.toList().also { indexCache = it }
    }

    /** All episodes of one website series (following its pages), tagged with our name for the show. */
    suspend fun siteSeriesEpisodes(name: String, canonical: String): List<Episode> {
        val out = LinkedHashMap<Int, Episode>()
        var page = 1
        var pages = 1
        while (page <= pages && page <= 12) {
            val url = Site.seriesUrl(name) + (if (page > 1) "&p=$page" else "")
            val p = Site.loadPage(url, name, false, ttlMinutes = 7 * 24 * 60)
            pages = maxOf(pages, p.pages)
            var added = 0
            for (e in p.episodes) {
                if (e.sec() !in 300..4500) continue
                if (out.putIfAbsent(e.id, e.copy(series = canonical)) == null) added++
            }
            if (page > 1 && added == 0) break
            page++
            delay(250)
        }
        return out.values.toList()
    }
}
