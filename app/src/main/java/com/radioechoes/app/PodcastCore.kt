package com.radioechoes.app

import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource

/*
 * Podcasts: reading the built-in list, reading a podcast feed (RSS), and the small rules around it (new episodes,
 * hiding feeds that do not work, searching). No Android classes here, so it can be tested on a computer.
 */

/** Podcast episodes have ids in their own band, below the live stations, recordings and OTRCAT. */
const val PODCAST_ID_BASE = -1_800_000_000

class PodcastInfo(val name: String, val description: String, val url: String)

class PodEpisode(
    val guid: String,
    val title: String,
    val audioUrl: String,
    val publishedMs: Long,
    val durationSec: Int,
    val description: String,
    val image: String
)

class PodFeed(val title: String, val description: String, val image: String, val episodes: List<PodEpisode>)

/** What a check of one feed found: it works, it is gone or empty, or we cannot tell (no internet, busy server). */
enum class FeedVerdict { OK, DEAD, UNSURE }

object PodcastCore {
    /** A feed that did not work is left out of the list for this long. */
    const val FAIL_HIDE_MS = 7L * 24 * 3600 * 1000
    private const val MAX_EPISODES = 300

    /** The address with stray spaces, quotes and the backticks that spreadsheets add taken off. */
    fun cleanUrl(s: String): String = s.trim().trim('`', '"', '\'', '<', '>').trim()

    fun isWebAddress(s: String): Boolean {
        val u = cleanUrl(s)
        return (u.startsWith("http://") || u.startsWith("https://")) && u.length > 10 && !u.contains(' ')
    }

    /** Reads the built-in list: a CSV with the columns name, description, url (quotes and commas inside quotes are fine). */
    fun parseList(csv: String): List<PodcastInfo> {
        val rows = csvRows(csv)
        if (rows.isEmpty()) return emptyList()
        val head = rows[0].map { it.trim().lowercase() }
        val ni = head.indexOf("name").takeIf { it >= 0 } ?: 0
        val di = head.indexOf("description").takeIf { it >= 0 } ?: 1
        val ui = head.indexOf("url").takeIf { it >= 0 } ?: 2
        val seen = HashSet<String>()
        val out = ArrayList<PodcastInfo>()
        for (r in rows.drop(1)) {
            val name = r.getOrNull(ni)?.trim().orEmpty()
            val url = cleanUrl(r.getOrNull(ui).orEmpty())
            if (name.isEmpty() || !isWebAddress(url) || !seen.add(url.lowercase())) continue
            out.add(PodcastInfo(name, r.getOrNull(di)?.trim().orEmpty(), url))
        }
        return out
    }

    private fun csvRows(text: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cur = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> { cur.append('"'); i++ }
                c == '"' -> quoted = !quoted
                !quoted && c == ',' -> { row.add(cur.toString()); cur.setLength(0) }
                !quoted && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row.add(cur.toString()); cur.setLength(0)
                    if (row.any { it.isNotEmpty() }) rows.add(row)
                    row = ArrayList()
                }
                else -> cur.append(c)
            }
            i++
        }
        if (cur.isNotEmpty() || row.isNotEmpty()) {
            row.add(cur.toString())
            if (row.any { it.isNotEmpty() }) rows.add(row)
        }
        return rows
    }

    /** "1:02:03", "45:10" or "3723" (seconds) as a number of seconds; 0 when it is not understood. */
    fun parseDuration(s: String): Int {
        val t = s.trim()
        if (t.isEmpty()) return 0
        val parts = t.split(':')
        if (parts.any { it.isEmpty() || !it.all { ch -> ch.isDigit() } }) return 0
        return try {
            when (parts.size) {
                1 -> parts[0].toInt()
                2 -> parts[0].toInt() * 60 + parts[1].toInt()
                3 -> parts[0].toInt() * 3600 + parts[1].toInt() * 60 + parts[2].toInt()
                else -> 0
            }
        } catch (e: NumberFormatException) {
            0
        }
    }

    fun durationText(sec: Int): String =
        if (sec <= 0) "" else "%02d:%02d:%02d".format(sec / 3600, sec % 3600 / 60, sec % 60)

    private val DATE_FORMATS = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z", "EEE, d MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm Z",
        "dd MMM yyyy HH:mm:ss Z", "yyyy-MM-dd'T'HH:mm:ssZ", "yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd"
    )

    /** A feed date (RFC 822 such as "Tue, 10 Jun 2025 08:00:00 +0000", or ISO) in milliseconds; 0 when not understood. */
    fun parseDate(s: String): Long {
        val t = s.trim()
        if (t.isEmpty()) return 0L
        for (f in DATE_FORMATS) {
            try {
                val fmt = SimpleDateFormat(f, Locale.US)
                fmt.timeZone = TimeZone.getTimeZone("UTC")
                return fmt.parse(t)?.time ?: continue
            } catch (e: Exception) {
                // try the next format
            }
        }
        return 0L
    }

    /** The app's own date text, "1947.03.02" (in UTC), or "" when there is no date. */
    fun dateText(ms: Long): String {
        if (ms <= 0) return ""
        val fmt = SimpleDateFormat("yyyy.MM.dd", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(java.util.Date(ms))
    }

    fun episodeId(audioUrl: String): Int = PODCAST_ID_BASE - (audioUrl.hashCode() and 0x3ffffff)

    private fun kids(e: Element): List<Element> {
        val out = ArrayList<Element>()
        var n: Node? = e.firstChild
        while (n != null) {
            if (n.nodeType == Node.ELEMENT_NODE) out.add(n as Element)
            n = n.nextSibling
        }
        return out
    }

    private fun Element.child(tag: String): Element? = kids(this).firstOrNull { it.tagName.equals(tag, ignoreCase = true) }

    private fun Element.childText(tag: String): String = child(tag)?.textContent?.trim().orEmpty()

    /**
     * Reads a podcast feed. Returns null when [xml] is not an RSS feed with a channel. Episodes without an audio address
     * are dropped; the rest are newest first. Feeds that try to define their own XML entities are refused.
     */
    fun parseFeed(xml: String): PodFeed? {
        val text = xml.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        if (text.isEmpty() || text.contains("<!ENTITY", ignoreCase = true)) return null
        val doc = try {
            val f = DocumentBuilderFactory.newInstance()
            try {
                f.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            } catch (e: Exception) {
                // not every XML reader knows this switch
            }
            f.newDocumentBuilder().parse(InputSource(StringReader(text)))
        } catch (e: Exception) {
            return null
        }
        val channel = doc.getElementsByTagName("channel").item(0) as? Element ?: return null
        val image = channel.child("itunes:image")?.getAttribute("href").orEmpty().ifBlank {
            channel.child("image")?.childText("url").orEmpty()
        }
        val eps = ArrayList<PodEpisode>()
        for (item in kids(channel).filter { it.tagName.equals("item", ignoreCase = true) }) {
            val enc = item.child("enclosure")
            val audio = cleanUrl(enc?.getAttribute("url").orEmpty())
            if (!isWebAddress(audio)) continue
            val title = item.childText("title").ifBlank { "Episode" }
            val desc = item.childText("itunes:summary").ifBlank { item.childText("description") }
            eps.add(
                PodEpisode(
                    guid = item.childText("guid").ifBlank { audio },
                    title = CommonsParse.stripHtml(title),
                    audioUrl = audio,
                    publishedMs = parseDate(item.childText("pubDate")),
                    durationSec = parseDuration(item.childText("itunes:duration")),
                    description = CommonsParse.stripHtml(desc).take(600),
                    image = item.child("itunes:image")?.getAttribute("href").orEmpty()
                )
            )
        }
        // newest first; episodes without a date keep their place in the feed (feeds list newest first)
        val sorted = if (eps.any { it.publishedMs > 0 }) eps.sortedByDescending { it.publishedMs } else eps
        return PodFeed(
            title = CommonsParse.stripHtml(channel.childText("title")).ifBlank { "Podcast" },
            description = CommonsParse.stripHtml(channel.childText("itunes:summary").ifBlank { channel.childText("description") }).take(800),
            image = image,
            episodes = sorted.take(MAX_EPISODES)
        )
    }

    /** One feed episode as an app episode (plays and downloads like any other). */
    fun toEpisode(feed: PodFeed, e: PodEpisode): Episode = Episode(
        id = episodeId(e.audioUrl),
        title = e.title,
        series = feed.title,
        date = dateText(e.publishedMs),
        duration = durationText(e.durationSec),
        size = "",
        genre = "",
        url = e.audioUrl,
        art = e.image.ifBlank { feed.image }
    )

    /** The episodes published after [lastSeenMs] (newest first). */
    fun newer(episodes: List<PodEpisode>, lastSeenMs: Long): List<PodEpisode> =
        episodes.filter { it.publishedMs > lastSeenMs }.sortedByDescending { it.publishedMs }

    fun newestMs(episodes: List<PodEpisode>): Long = episodes.maxOfOrNull { it.publishedMs } ?: 0L

    /**
     * Decides what to do with a feed from the answer it gave: [httpCode] (0 if there was none), what [PodcastCore.parseFeed]
     * made of the text, and whether the connection itself failed. A feed is DEAD only when the website says it is gone
     * (404, 410, 451), or answers fine but sends something that is not a feed or a feed without episodes. Trouble with the
     * connection, a busy or blocking server (429, 403, 5xx) is UNSURE, so a missing internet connection never removes anything.
     */
    fun judge(httpCode: Int, feed: PodFeed?, networkError: Boolean): FeedVerdict = when {
        networkError -> FeedVerdict.UNSURE
        httpCode in 200..299 -> if (feed != null && feed.episodes.isNotEmpty()) FeedVerdict.OK else FeedVerdict.DEAD
        httpCode == 404 || httpCode == 410 || httpCode == 451 -> FeedVerdict.DEAD
        else -> FeedVerdict.UNSURE
    }

    const val AUTO_RETRY_EVERY_MS = 7L * 24 * 3600 * 1000

    /** The feed addresses marked as failed, from the saved keys ("failed:" + address). */
    fun failedUrls(prefKeys: Collection<String>): List<String> =
        prefKeys.filter { it.startsWith("failed:") }.map { it.removePrefix("failed:") }.filter { it.isNotBlank() }.sorted()

    /** True when the quiet weekly retry of failed feeds is due (never run, a week ago, or the clock went back). */
    fun autoRetryDue(lastMs: Long, nowMs: Long): Boolean = lastMs <= 0 || nowMs < lastMs || nowMs - lastMs >= AUTO_RETRY_EVERY_MS

    fun isHidden(failedAtMs: Long, nowMs: Long): Boolean = failedAtMs > 0 && nowMs - failedAtMs < FAIL_HIDE_MS

    /** Podcasts whose name or description contains every word of [query]; the whole list for a blank query. */
    fun search(list: List<PodcastInfo>, query: String): List<PodcastInfo> {
        val words = query.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return list
        return list.filter { p ->
            val hay = (p.name + " " + p.description).lowercase()
            words.all { hay.contains(it) }
        }
    }

    fun hostOf(url: String): String = cleanUrl(url).substringAfter("://").substringBefore('/').removePrefix("www.")
}
