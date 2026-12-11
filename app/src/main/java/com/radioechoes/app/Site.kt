package com.radioechoes.app

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.select.NodeTraversor
import org.jsoup.select.NodeVisitor
import java.io.IOException
import android.content.Context
import java.io.File
import java.net.URLDecoder
import java.security.MessageDigest
import java.net.URLEncoder
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/** Reads radioechoes.com pages and turns them into app data. */
object Site {
    const val BASE = "https://radioechoes.com"
    const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

    val RECENT = "$BASE/?page=recent"
    val ALL_SERIES = "$BASE/?page=series_all"
    val GENRES = "$BASE/?page=genre"
    val COLLECTIONS = "$BASE/?page=collections"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val cache = object : LinkedHashMap<String, Pair<Long, String>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, String>>?): Boolean = size > 12
    }

    private val playCache = HashMap<Int, PlayInfo>()

    fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
    fun seriesUrl(name: String) = "$BASE/?page=series&series=${enc(name)}"
    fun genreUrl(name: String) = "$BASE/?page=genre&genre=${enc(name)}"
    fun collectionUrl(slug: String) = "$BASE/?page=collection&c=${enc(slug)}"
    fun playUrl(id: Int) = "$BASE/?page=play_download&mode=play&id=$id"
    fun onThisDayUrl(): String =
        "$BASE/?page=onthisday&date=" + SimpleDateFormat("MM-dd", Locale.US).format(Date())

    // ---------- network ----------

    private var dir: File? = null

    /** Gives the site reader a place on the phone to remember pages and audio addresses. */
    fun init(ctx: Context) { dir = ctx.cacheDir }

    private fun pageFile(url: String): File? {
        val d = dir ?: return null
        val h = MessageDigest.getInstance("MD5").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
        val folder = File(d, "pages")
        folder.mkdirs()
        return File(folder, "$h.html")
    }

    private fun diskRead(url: String, maxAgeMs: Long): String? = try {
        val f = pageFile(url)
        if (f != null && f.exists() && System.currentTimeMillis() - f.lastModified() < maxAgeMs) f.readText() else null
    } catch (e: Exception) { null }

    private fun diskWrite(url: String, body: String) {
        try {
            val f = pageFile(url) ?: return
            f.writeText(body)
            val all = f.parentFile?.listFiles() ?: return
            if (all.size > 60) all.sortedBy { it.lastModified() }.take(all.size - 50).forEach { it.delete() }
        } catch (e: Exception) { }
    }

    /**
     * Fetches a page. Pages seen recently (default 30 minutes) open instantly from the phone, and if the website
     * cannot be reached an older saved copy (up to a week) is used instead of an error.
     */
    fun getHtml(url: String, useCache: Boolean = true, ttlMinutes: Int = 30): String {
        if (useCache) {
            synchronized(cache) {
                val hit = cache[url]
                if (hit != null && System.currentTimeMillis() - hit.first < 5 * 60_000) return hit.second
            }
            diskRead(url, ttlMinutes * 60_000L)?.let { return it }
        }
        try {
            val req = Request.Builder().url(url).header("User-Agent", UA).build()
            client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) throw IOException("The website answered with error ${r.code}")
                val body = r.body?.string() ?: throw IOException("The website sent an empty page")
                if (useCache) {
                    synchronized(cache) { cache[url] = System.currentTimeMillis() to body }
                    diskWrite(url, body)
                }
                return body
            }
        } catch (e: IOException) {
            if (useCache) diskRead(url, 7L * 24 * 3600 * 1000)?.let { return it }
            throw e
        }
    }

    /** Fetches any address as plain text (used for the Internet Archive). No saved copy is kept. */
    fun rawGet(url: String): String {
        val req = Request.Builder().url(url).header("User-Agent", UA).build()
        return client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("The Internet Archive answered with error ${r.code}")
            r.body?.string() ?: throw IOException("The Internet Archive sent an empty answer")
        }
    }

    suspend fun loadPage(url: String, defaultSeries: String?, seriesAreItems: Boolean, ttlMinutes: Int = 30): Page =
        withContext(Dispatchers.IO) {
            val doc = Jsoup.parse(getHtml(url, ttlMinutes = ttlMinutes), url)
            parsePage(doc, defaultSeries, seriesAreItems)
        }

    private val BUILT_IN_GENRES = listOf(
        "Adventure", "Comedy", "Detective", "Drama", "Espanol", "Historical", "Kids", "Miscellaneous", "Mystery",
        "News", "Patriotic", "Quiz", "Religion", "SciFi", "Soap", "Sports", "Talk", "Thriller", "Variety", "Western", "WW2"
    )

    /** The genre page is a collapsed list: one group per genre with its name and episode count. */
    fun parseGenres(doc: Document): List<LinkItem> {
        val out = LinkedHashMap<String, LinkItem>()
        for (g in doc.select("div.genreGroup[data-genre]")) {
            val key = g.attr("data-genre").removePrefix("OTR-")
            if (key.isBlank()) continue
            val count = g.selectFirst("a.toggle.genre .episodeCountsRight")?.text()?.trim().orEmpty()
            out.putIfAbsent(key, LinkItem(key, count))
        }
        if (out.isEmpty()) {
            for (a in doc.select("a[href]")) {
                val g = param(a.attr("href"), "genre")
                if (param(a.attr("href"), "page") == "genre" && !g.isNullOrBlank() && g != "all") {
                    out.putIfAbsent(g, LinkItem(g, a.text().trim().removePrefix(g).trim()))
                }
            }
        }
        return out.values.toList()
    }

    suspend fun loadGenres(): List<LinkItem> = withContext(Dispatchers.IO) {
        val found = try { parseGenres(Jsoup.parse(getHtml(GENRES, ttlMinutes = 1440), GENRES)) } catch (e: Exception) { emptyList() }
        found.ifEmpty { BUILT_IN_GENRES.map { LinkItem(it, "") } }
    }

    fun genreSeriesUrl(key: String) = "$BASE/parsers/genre_series.php?genre=OTR-${enc(key)}"

    /** Every series in one genre, with episode counts, in a single request. */
    suspend fun loadGenreSeries(key: String): Page = withContext(Dispatchers.IO) {
        parseGenreSeries(getHtml(genreSeriesUrl(key), ttlMinutes = 1440), "OTR-$key")
    }

    fun parseGenreSeries(json: String, apiKey: String): Page {
        val groups = JSONObject(json).getJSONObject("groups")
        val html = groups.optString(apiKey).ifEmpty {
            groups.keys().asSequence().firstOrNull()?.let { groups.getString(it) }.orEmpty()
        }
        val doc = Jsoup.parseBodyFragment(html, BASE)
        val series = LinkedHashMap<String, SeriesItem>()
        for (a in doc.select("div.seriesItem a.seriesName")) {
            val name = param(a.attr("href"), "series") ?: continue
            val count = Regex("^[\\d,]+").find(a.selectFirst(".episodeCountsRight")?.text()?.trim().orEmpty())?.value.orEmpty()
            series.putIfAbsent(name, SeriesItem(name, count))
        }
        return Page(emptyList(), series.values.toList())
    }

    suspend fun loadCollections(): List<LinkItem> = withContext(Dispatchers.IO) {
        val doc = Jsoup.parse(getHtml(COLLECTIONS), COLLECTIONS)
        val out = LinkedHashMap<String, LinkItem>()
        for (a in doc.select("a[href]")) {
            val href = a.attr("href")
            if (param(href, "page") == "collection") {
                val slug = param(href, "c")
                if (!slug.isNullOrBlank()) {
                    out.putIfAbsent(slug, LinkItem(slug, a.text().trim().ifBlank { slug }))
                }
            }
        }
        out.values.toList()
    }

    // ---------- search ----------

    private data class SearchForm(val action: String, val nameKey: String, val hidden: List<Pair<String, String>>)

    private var searchForm: SearchForm? = null

    suspend fun searchUrl(q: String): String = withContext(Dispatchers.IO) {
        val f = searchForm ?: discoverSearch().also { searchForm = it }
        val b = Uri.parse(f.action).buildUpon().clearQuery()
        f.hidden.forEach { b.appendQueryParameter(it.first, it.second) }
        b.appendQueryParameter(f.nameKey, q)
        b.build().toString()
    }

    suspend fun searchPageUrl(q: String, p: Int): String = searchUrl(q) + (if (p > 1) "&p=$p" else "")

    private fun discoverSearch(): SearchForm {
        try {
            val doc = Jsoup.parse(getHtml("$BASE/"), "$BASE/")
            for (form in doc.select("form")) {
                if (form.attr("method").lowercase() == "post") continue
                val input = form.select("input").firstOrNull {
                    val t = it.attr("type").lowercase()
                    (t == "search" || t == "text" || t == "") && it.hasAttr("name")
                } ?: continue
                val hidden = form.select("input[type=hidden][name]").map { it.attr("name") to it.attr("value") }
                val action = form.absUrl("action").ifBlank { "$BASE/" }
                return SearchForm(action, input.attr("name"), hidden)
            }
        } catch (e: Exception) {
            // use the fallback below
        }
        return SearchForm("$BASE/", "q", listOf("page" to "search"))
    }

    // ---------- single episode / audio file ----------

    private val MP3 = Regex("""https?://[^\s"'<>]+\.(?:mp3|m4a|ogg)""", RegexOption.IGNORE_CASE)

    fun fetchPlayInfo(id: Int): PlayInfo? {
        synchronized(playCache) { playCache[id]?.let { return it } }
        val html = getHtml(playUrl(id), useCache = false)
        val mp3 = MP3.find(html)?.value?.replace("&amp;", "&") ?: return null
        val doc = Jsoup.parse(html, BASE)
        val text = doc.body().text()
        val m = Regex("""Now Playing:\s*(.+?)\s*Original Broadcast Date:\s*(\S+)""").find(text)
        val seriesName = doc.select("a[href]").firstNotNullOfOrNull { a ->
            val h = a.attr("href")
            if (param(h, "page") == "series") param(h, "series") else null
        }.orEmpty()
        var title = m?.groupValues?.get(1)?.trim().orEmpty()
        if (title.isBlank()) {
            title = doc.title().removePrefix("Play:").trim().removePrefix(seriesName).trimStart(' ', '-').trim()
        }
        if (title.isBlank()) title = "Episode $id"
        val date = m?.groupValues?.get(2).orEmpty()
        val info = PlayInfo(Episode(id, title, seriesName, date), mp3)
        synchronized(playCache) { playCache[id] = info }
        return info
    }

    private fun mp3File(id: Int): File? {
        val d = dir ?: return null
        val folder = File(d, "mp3")
        folder.mkdirs()
        return File(folder, "$id.txt")
    }

    /** The audio address of an episode: remembered on the phone once found, so the next play starts faster. */
    fun resolveMp3(id: Int): String? {
        try {
            val f = mp3File(id)
            if (f != null && f.exists() && System.currentTimeMillis() - f.lastModified() < 30L * 24 * 3600 * 1000) {
                f.readText().trim().ifEmpty { null }?.let { return it }
            }
        } catch (e: Exception) { }
        val mp3 = fetchPlayInfo(id)?.mp3
        if (mp3 != null) try { mp3File(id)?.writeText(mp3) } catch (e: Exception) { }
        return mp3
    }

    /** Forget a remembered address (for example when it stopped working). */
    fun forgetMp3(id: Int) {
        try { mp3File(id)?.delete() } catch (e: Exception) { }
        synchronized(playCache) { playCache.remove(id) }
    }

    suspend fun randomEpisode(): Episode? = withContext(Dispatchers.IO) {
        repeat(8) {
            val id = Random.nextInt(1, 130200)
            try {
                val info = fetchPlayInfo(id)
                if (info != null) return@withContext info.ep
            } catch (e: Exception) {
                // try another number
            }
        }
        null
    }

    // ---------- parsing ----------

    fun param(href: String, key: String): String? {
        val query = href.substringAfter('?', "").substringBefore('#')
        if (query.isEmpty()) return null
        for (pair in query.split('&')) {
            val eq = pair.indexOf('=')
            val k = try { URLDecoder.decode(if (eq < 0) pair else pair.substring(0, eq), "UTF-8") } catch (e: Exception) { continue }
            if (k == key) {
                return try { URLDecoder.decode(if (eq < 0) "" else pair.substring(eq + 1), "UTF-8") } catch (e: Exception) { null }
            }
        }
        return null
    }

    private val BLOCK = setOf(
        "div", "p", "li", "tr", "td", "th", "ul", "ol", "table", "section", "article", "header", "footer",
        "main", "nav", "h1", "h2", "h3", "h4", "h5", "h6", "br", "form", "dd", "dt", "dl"
    )

    private val META = Regex("""([\dx]{4}\.[\dx]{2}\.[\dx]{2})\s*[·•|]\s*(\d{1,3}:\d{2}:\d{2})\s*[·•|]\s*([\d.,]+\s*[KMGkmg]?B)""")
    private val COUNT_TAIL = Regex("""\d[\d,]*\s+episodes?\s*$""", RegexOption.IGNORE_CASE)

    private fun countOf(text: String, name: String): String {
        val rest = text.removePrefix(name).trim()
        Regex("""^([\d,]+)\s+episodes?""", RegexOption.IGNORE_CASE).find(rest)?.let { return it.groupValues[1] }
        return Regex("""(\d[\d,]*)\s+episodes?\s*$""", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1).orEmpty()
    }

    /**
     * Walks the page in reading order. Every time it meets a "Play" link, the text collected since the
     * previous episode is that episode's title / date / length / size.
     */
    fun parsePage(doc: Document, defaultSeries: String?, seriesAreItems: Boolean): Page {
        val episodes = ArrayList<Episode>()
        val series = LinkedHashMap<String, SeriesItem>()
        val buf = StringBuilder()
        val flags = ArrayDeque<Boolean>()
        var curSeries: String? = null
        var skip = 0

        NodeTraversor.traverse(object : NodeVisitor {
            override fun head(node: Node, depth: Int) {
                if (node is TextNode) {
                    if (skip == 0) buf.append(node.text())
                    return
                }
                if (node !is Element) return
                var inc = false
                val tag = node.normalName()
                if (tag == "script" || tag == "style" || tag == "noscript" || tag == "select") {
                    inc = true
                } else if (tag == "a") {
                    val href = node.attr("href")
                    val page = param(href, "page")
                    if (page == "play_download") {
                        inc = true
                        if (param(href, "mode") != "download") {
                            val id = param(href, "id")?.toIntOrNull()
                            if (id != null) {
                                buildEpisode(id, buf.toString(), curSeries ?: defaultSeries)?.let { episodes.add(it) }
                            }
                            buf.setLength(0)
                            curSeries = null
                        }
                    } else if (page == "series") {
                        val name = param(href, "series")
                        if (name != null) {
                            val text = node.text().trim()
                            if (seriesAreItems || COUNT_TAIL.containsMatchIn(text)) {
                                series.putIfAbsent(name, SeriesItem(name, countOf(text, name)))
                                inc = true
                            } else {
                                curSeries = name
                            }
                        }
                    }
                }
                if (inc) skip++
                flags.addLast(inc)
                if (tag in BLOCK) buf.append('\n')
            }

            override fun tail(node: Node, depth: Int) {
                if (node !is Element) return
                if (flags.removeLast()) skip--
                if (node.normalName() in BLOCK) buf.append('\n')
            }
        }, doc.body())

        // Newer pages mark every episode as a row with clear parts; read those directly when present.
        val rows = doc.select("div.reEp[data-id]")
        val finalEpisodes = if (rows.isNotEmpty()) rows.mapNotNull { rowEpisode(it, defaultSeries) } else episodes
        val text = doc.body().text()
        val pages = Regex("""page\s+\d+\s+of\s+(\d+)""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 1
        val total = Regex("""([\d,]+)\s+episodes?\s+matching""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull() ?: 0
        return Page(finalEpisodes, series.values.toList(), pages, total)
    }

    private val DATE_X = Regex("""[\dx]{4}\.[\dx]{2}\.[\dx]{2}""")

    /** One episode row: title, series, date, length, size and genre, each read from its own part of the row. */
    fun rowEpisode(r: Element, defaultSeries: String?): Episode? {
        val id = r.attr("data-id").toIntOrNull() ?: return null
        val seriesLink = r.selectFirst("a.reEpSeries")
        val series = seriesLink?.let { param(it.attr("href"), "series") ?: it.text().trim() } ?: defaultSeries.orEmpty()
        val title = cleanTitle(r.selectFirst(".reEpTitle")?.text().orEmpty().trim(), series).ifBlank { "Episode $id" }
        val date = r.selectFirst("span[title=\"Original broadcast date\"]")?.text()?.trim().orEmpty()
            .ifEmpty { DATE_X.find(r.attr("data-name"))?.value.orEmpty() }
        val length = r.selectFirst("span[title=\"Length\"]")?.text()?.trim().orEmpty()
        val size = r.selectFirst("span[title=\"File size\"]")?.text()?.trim().orEmpty()
        val genre = r.selectFirst(".reEpMeta a[href*=\"page=genre\"]")?.text()?.trim().orEmpty()
        return Episode(id, title, series, date, length, size, genre)
    }

    private fun buildEpisode(id: Int, raw: String, series: String?): Episode? {
        val lines = raw.split('\n')
            .map { it.replace('\u00a0', ' ').replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotEmpty() }
        var title: String
        var date = ""
        var dur = ""
        var size = ""
        var genre = ""
        val idx = lines.indexOfLast { META.containsMatchIn(it) }
        if (idx >= 0) {
            val line = lines[idx]
            val m = META.find(line)!!
            date = m.groupValues[1]
            dur = m.groupValues[2]
            size = m.groupValues[3].trim()
            val before = line.substring(0, m.range.first).trim()
            title = if (before.isNotEmpty()) before else lines.getOrNull(idx - 1).orEmpty()
            genre = line.substring(m.range.last + 1).split('·', '•', '|')
                .map { it.trim() }
                .firstOrNull { it.isNotEmpty() && !it.startsWith("Added") }
                .orEmpty()
        } else {
            title = lines.lastOrNull().orEmpty()
        }
        title = cleanTitle(title, series)
        if (title.isBlank()) title = "Episode $id"
        return Episode(id, title, series.orEmpty(), date, dur, size, genre)
    }

    private fun cleanTitle(t0: String, series: String?): String {
        var t = t0
        for (marker in listOf("find an episode:", "filter the list:")) {
            val k = t.lastIndexOf(marker)
            if (k >= 0) t = t.substring(k + marker.length)
        }
        t = t.trim().trimStart('×', ' ').trim()
        if (!series.isNullOrBlank()) {
            val i = t.indexOf(series)
            if (i in 0..8 && t.substring(0, i).all { it.isDigit() || it == ' ' }) {
                val rest = t.substring(i + series.length).trimStart()
                if (rest.isNotEmpty() && rest[0] in "—–-:·") {
                    val stripped = rest.trimStart('—', '–', '-', ':', '·', ' ').trim()
                    if (stripped.isNotBlank()) t = stripped
                }
            }
        }
        return t.trim()
    }
}
