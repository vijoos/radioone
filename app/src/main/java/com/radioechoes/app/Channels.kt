package com.radioechoes.app

import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.Random

/** The build workflow replaces REPO_PLACEHOLDER with owner/repo/branch. Works only if the repo is public. */
const val CATALOG_URL = "https://raw.githubusercontent.com/REPO_PLACEHOLDER/catalog.json"

class Station(val key: String, val name: String, val color: Color, val icon: String)

fun Episode.sec(): Long {
    val p = duration.split(":").mapNotNull { it.trim().toLongOrNull() }
    return when (p.size) {
        3 -> p[0] * 3600 + p[1] * 60 + p[2]
        2 -> p[0] * 60 + p[1]
        else -> 0L
    }
}

fun hms(sec: Long): String = "%d:%02d:%02d".format(sec / 3600, sec % 3600 / 60, sec % 60)

/** Catalog dates are "YYYY-MM-DD", "YYYY-MM" or "YYYY"; the site writes "YYYY.MM.DD" with xx for unknown parts. */
fun siteDate(a: String): String = when {
    a.length >= 10 -> a.substring(0, 4) + "." + a.substring(5, 7) + "." + a.substring(8, 10)
    a.length == 7 -> a.substring(0, 4) + "." + a.substring(5, 7) + ".xx"
    a.length == 4 -> "$a.xx.xx"
    else -> a
}

fun fmtAired(d: String): String {
    val p = d.split(".", "-")
    val y = p.getOrNull(0)?.takeIf { it.length == 4 && it.all(Char::isDigit) } ?: return ""
    val m = p.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..12 } ?: return y
    val mn = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")[m - 1]
    val day = p.getOrNull(2)?.toIntOrNull()
    return if (day != null) "$day $mn $y" else "$mn $y"
}

fun iconRes(ctx: Context, name: String): Int {
    val id = ctx.resources.getIdentifier("ic_$name", "drawable", ctx.packageName)
    return if (id != 0) id else R.drawable.ic_radio
}

/** A channel's fixed, seeded playlist. The "on air" episode is derived from the clock. */
class Sched(val eps: List<Episode>) {
    private val total: Long = eps.fold(0L) { a, e -> a + e.sec() }

    fun locate(nowSec: Long): Pair<Int, Long> {
        if (total <= 0) return Pair(0, 0L)
        var t = Math.floorMod(nowSec - Channels.EPOCH, total)
        for ((i, e) in eps.withIndex()) {
            if (t < e.sec()) return Pair(i, t)
            t -= e.sec()
        }
        return Pair(0, 0L)
    }

    companion object {
        fun build(name: String, raw: List<Episode>): Sched {
            val rnd = Random(name.hashCode().toLong())
            val bySeries = raw.groupBy { it.series }.toSortedMap()
                .mapValues { en -> en.value.sortedBy { it.title }.shuffled(rnd).toMutableList() }
            val keys = bySeries.keys.toList()
            val out = ArrayList<Episode>()
            var last: String? = null
            while (true) {
                val avail = keys.filter { bySeries[it]!!.isNotEmpty() }
                if (avail.isEmpty()) break
                val pool = avail.filter { it != last }.ifEmpty { avail }
                val s = pool[rnd.nextInt(pool.size)]
                out.add(bySeries[s]!!.removeAt(0))
                last = s
            }
            return Sched(out)
        }
    }
}

class SeriesCfg(val name: String, val also: List<String>, val re: String?)

object Channels {
    const val EPOCH = 1_700_000_000L
    private val BG = 0xFF0E0F11.toInt()
    private val palette = listOf(0xFFFB923C, 0xFF60A5FA, 0xFFA3E635, 0xFFF87171, 0xFF2DD4BF, 0xFFFACC15, 0xFFC084FC)
        .map { Color(it.toInt()) }

    val saved = Station("fav", "Saved", Color(0xFFF472B6), "heart")
    val more = Station("more", "More stations", Color(0xFFB0B3BA), "more")
    val mix = Station("mix", "Surprise me", Color(0xFFE879F9), "shuffle")
    val todayStation = Station("today", "On this day", Color(0xFF2DD4BF), "calendar")
    fun decade(d: Int) = Station("d$d", "${d}s", Color(0xFF94A3B8), "clock")
    fun siteStation(g: String): Station {
        val icon = when (g) {
            "Comedy", "Kids" -> "comedy"
            "Detective" -> "detective"
            "Drama", "Soap" -> "drama"
            "Mystery" -> "mystery"
            "SciFi" -> "scifi"
            "Thriller" -> "horror"
            "Western" -> "western"
            "Quiz", "Variety" -> "shuffle"
            "Historical", "WW2", "Patriotic", "News" -> "clock"
            else -> "radio"
        }
        return Station("site:$g", g, palette[Math.abs(g.hashCode()) % palette.size], icon)
    }

    var stations by mutableStateOf<List<Station>>(emptyList())
        private set
    var siteGenres by mutableStateOf<List<LinkItem>>(emptyList())
        private set
    var decades by mutableStateOf<List<Int>>(emptyList())
        private set
    var current by mutableStateOf<Station?>(null)
    var status by mutableStateOf<String?>(null)
    var building by mutableStateOf<String?>(null)

    private val byKey = HashMap<String, List<Episode>>()
    private val archiveOnly = HashMap<String, List<Episode>>()
    private val seriesCfg = HashMap<String, List<SeriesCfg>>()
    private var builtTag = "0"
    private var merging = false
    private var mergeJob: Job? = null
    var mergeStatus by mutableStateOf<String?>(null)
    private var all: List<Episode> = emptyList()
    private var sched: Sched? = null
    private var next = 0
    private var lastEps: List<Episode> = emptyList()
    private var lastLine = ""
    private var loaded = false
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pending: (() -> Unit)? = null
    private val main = Handler(Looper.getMainLooper())
    private val fallback = Runnable { startPending() }
    private val artCache = HashMap<String, ByteArray>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // ---------- loading ----------

    private var catalogReady = false

    /** Reads the channel catalog and gets the speech ready: enough to tune "Surprise me", without the slower extras below. */
    suspend fun ensureCatalog(ctx: Context) {
        if (catalogReady) return
        catalogReady = true
        if (tts == null) initTts(ctx.applicationContext)
        withContext(Dispatchers.IO) { readCatalog(ctx.applicationContext) }
    }

    suspend fun ensureLoaded(ctx: Context) {
        if (loaded) return
        loaded = true
        ensureCatalog(ctx)
        startMerge(ctx.applicationContext)
        refreshRemote(ctx.applicationContext)
        siteGenres = Site.loadGenres()
        try { SeriesDirectory.load() } catch (e: CancellationException) { throw e } catch (e: Exception) { }
    }

    private fun builtOf(t: String): String = try { JSONObject(t).optString("built", "") } catch (e: Exception) { "" }

    private fun catalogText(ctx: Context): String {
        val bundled = ctx.assets.open("catalog.json").bufferedReader().use { it.readText() }
        val f = File(ctx.filesDir, "catalog.json")
        if (f.exists()) {
            try {
                val t = f.readText()
                if (builtOf(t) > builtOf(bundled)) return t
            } catch (e: Exception) { }
        }
        return bundled
    }

    private fun fromCatalog(o: JSONObject, genre: String): Episode {
        val url = o.getString("u")
        val p = o.optString("p", "")
        return Episode(-1 - (url.hashCode() and 0x3fffffff), o.getString("t"), o.getString("s"),
            siteDate(o.optString("a", "")), hms(o.getLong("d")), "", genre, url, emptyList(),
            if (p.isEmpty()) "" else "https://archive.org/download/$p")
    }

    private fun readCatalog(ctx: Context) {
        try {
            val js = JSONObject(catalogText(ctx))
            builtTag = js.optString("built", "0").filter { it.isLetterOrDigit() }
            val meta = js.optJSONArray("meta")
            val chs = js.getJSONObject("channels")
            val cv = js.optJSONObject("covers")
            if (cv != null) {
                val found = HashMap<String, String>()
                for (k in cv.keys()) found[SiteMerge.norm(k)] = cv.getString(k)
                main.post { Art.covers = found }
            }
            val list = ArrayList<Station>()
            val everything = ArrayList<Episode>()
            if (meta != null) {
                for (i in 0 until meta.length()) {
                    val m = meta.getJSONObject(i)
                    val key = m.getString("key")
                    val a = chs.optJSONArray(key) ?: continue
                    val eps = ArrayList<Episode>()
                    for (k in 0 until a.length()) eps.add(fromCatalog(a.getJSONObject(k), m.getString("name")))
                    if (eps.isEmpty()) continue
                    archiveOnly[key] = eps
                    val sa = m.optJSONArray("series")
                    if (sa != null) {
                        seriesCfg[key] = (0 until sa.length()).map { j ->
                            val o = sa.getJSONObject(j)
                            val al = o.optJSONArray("also")
                            SeriesCfg(
                                o.getString("name"),
                                if (al == null) emptyList() else (0 until al.length()).map { al.getString(it) },
                                o.optString("re", "").ifEmpty { null }
                            )
                        }
                    }
                    list.add(Station(key, m.getString("name"), Color(android.graphics.Color.parseColor(m.getString("color"))), m.optString("icon", "radio")))
                    byKey[key] = eps
                    everything.addAll(eps)
                }
            }
            all = everything
            val counts = HashMap<Int, Int>()
            for (e in everything) {
                val y = e.date.take(4).toIntOrNull() ?: continue
                counts[y / 10 * 10] = (counts[y / 10 * 10] ?: 0) + 1
            }
            val dec = counts.filter { it.value >= 40 }.keys.sorted()
            val lastKey = ctx.getSharedPreferences("channels", Context.MODE_PRIVATE).getString("last", null)
            main.post {
                stations = list
                decades = dec
                if (current == null) current = list.firstOrNull { it.key == lastKey } ?: list.firstOrNull()
                if (list.isEmpty()) status = "The channel catalog is empty. Run the build action to create it."
            }
        } catch (e: Exception) {
            main.post { status = "Channel catalog not available: ${e.message}" }
        }
    }

    /** Downloads the newest catalog in the background; it is used from the next launch. */
    private fun refreshRemote(ctx: Context) {
        if (CATALOG_URL.contains("REPO_" + "PLACEHOLDER")) return
        Thread {
            try {
                val c = URL(CATALOG_URL).openConnection() as HttpURLConnection
                c.connectTimeout = 10000
                c.readTimeout = 30000
                if (c.responseCode == 200) {
                    val t = c.inputStream.bufferedReader().use { it.readText() }
                    JSONObject(t).getJSONObject("channels")
                    File(ctx.filesDir, "catalog.json").writeText(t)
                }
            } catch (e: Exception) { }
        }.start()
    }

    // ---------- adding RadioEchoes to the main channels ----------

    /** "both" (Archive first, RadioEchoes fills gaps), "archive" (Archive only) or "site" (RadioEchoes first). */
    fun sourceMode(ctx: Context): String =
        ctx.applicationContext.getSharedPreferences("channels", Context.MODE_PRIVATE).getString("sources", "both") ?: "both"

    fun setSourceMode(ctx: Context, mode: String) {
        val app = ctx.applicationContext
        app.getSharedPreferences("channels", Context.MODE_PRIVATE).edit().putString("sources", mode).apply()
        mergeJob?.cancel()
        merging = false
        for ((k, v) in archiveOnly) byKey[k] = v
        all = byKey.values.flatten()
        mergeStatus = null
        startMerge(app)
    }

    private fun mergedFile(ctx: Context, key: String, mode: String) = File(ctx.filesDir, "merged_${key}_${mode}_$builtTag.json")

    private fun loadMerged(ctx: Context, key: String, mode: String): List<Episode>? = try {
        val f = mergedFile(ctx, key, mode)
        if (f.exists() && System.currentTimeMillis() - f.lastModified() < 7L * 24 * 3600 * 1000) readEps(f.readText()).ifEmpty { null } else null
    } catch (e: Exception) { null }

    private fun writeMerged(ctx: Context, key: String, mode: String, eps: List<Episode>) {
        try { mergedFile(ctx, key, mode).writeText(writeEps(eps)) } catch (e: Exception) { }
    }

    /** In the background: for each channel, find its shows on RadioEchoes and combine them with the Archive ones. */
    private fun startMerge(ctx: Context) {
        val mode = sourceMode(ctx)
        if (merging || mode == "archive") return
        merging = true
        mergeJob = scope.launch {
            try {
                var index: List<SeriesItem>? = null
                var fetched = 0
                val keys = archiveOnly.keys.toList()
                for (key in keys) {
                    val cached = withContext(Dispatchers.IO) { loadMerged(ctx, key, mode) }
                    if (cached != null) {
                        byKey[key] = cached
                        all = byKey.values.flatten()
                        continue
                    }
                    mergeStatus = "Adding RadioEchoes episodes…"
                    val idx = index ?: SiteMerge.siteIndex().also { index = it }
                    val site = ArrayList<Episode>()
                    for (cfg in seriesCfg[key].orEmpty()) {
                        val name = SiteMerge.pickSeries(idx, listOfNotNull(cfg.re) + cfg.name + cfg.also) ?: continue
                        try {
                            site.addAll(SiteMerge.siteSeriesEpisodes(name, cfg.name))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) { }
                    }
                    val merged = SiteMerge.merge(archiveOnly[key].orEmpty(), site, mode == "site")
                    withContext(Dispatchers.IO) { writeMerged(ctx, key, mode, merged) }
                    byKey[key] = merged
                    all = byKey.values.flatten()
                    fetched++
                    mergeStatus = "Adding RadioEchoes episodes… $fetched/${keys.size}"
                }
                mergeStatus = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mergeStatus = "RadioEchoes episodes could not be added: ${e.message}"
            } finally {
                merging = false
            }
        }
    }

    // ---------- station sources ----------

    fun archiveEps(st: Station): List<Episode> = byKey[st.key].orEmpty()

    private fun ok(e: Episode): Boolean = e.sec() in 480..3900

    private val cum = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
    private fun doy(m: Int, d: Int) = cum[m - 1] + d

    private suspend fun todayEps(): List<Episode> = withContext(Dispatchers.IO) {
        try {
            val l = Site.loadPage(Site.onThisDayUrl(), null, false).episodes.filter { ok(it) }
            if (l.size >= 8) return@withContext l
        } catch (e: Exception) { }
        val cal = Calendar.getInstance()
        val t = doy(cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
        for (w in intArrayOf(0, 3, 10)) {
            val l = all.filter { e ->
                val d = e.date
                val m = if (d.length == 10) d.substring(5, 7).toIntOrNull() else null
                val dd = if (d.length == 10) d.substring(8, 10).toIntOrNull() else null
                if (m == null || dd == null || m < 1 || m > 12) false else {
                    val x = Math.abs(doy(m, dd) - t)
                    minOf(x, 365 - x) <= w
                }
            }
            if (l.size >= 8) return@withContext l
        }
        emptyList()
    }

    private fun writeEps(l: List<Episode>): String {
        val a = JSONArray()
        l.forEach { a.put(Backup.episodeJson(it)) }
        return a.toString()
    }

    private fun readEps(t: String): List<Episode> {
        val a = JSONArray(t)
        return (0 until a.length()).map { Backup.episodeFrom(a.getJSONObject(it)) }
    }

    /** Builds a station from one genre of radioechoes.com: a stable handful of series, cached for a week. */
    private suspend fun siteEps(ctx: Context, genre: String): List<Episode> = withContext(Dispatchers.IO) {
        val f = File(ctx.filesDir, "site_" + genre.replace(Regex("[^A-Za-z0-9]"), "_") + ".json")
        if (f.exists() && System.currentTimeMillis() - f.lastModified() < 7L * 24 * 3600 * 1000) {
            try { return@withContext readEps(f.readText()) } catch (e: Exception) { }
        }
        val page = Site.loadGenreSeries(genre)
        val out = ArrayList<Episode>()
        if (page.series.isEmpty()) {
            out.addAll(page.episodes.filter { ok(it) }.take(600))
        } else {
            for (n in page.series.map { it.name }.shuffled(Random(genre.hashCode().toLong())).take(14)) {
                if (out.size >= 700) break
                try {
                    out.addAll(Site.loadPage(Site.seriesUrl(n), n, false).episodes.filter { ok(it) }.take(120))
                } catch (e: Exception) { }
                delay(300)
            }
        }
        if (out.size >= 15) f.writeText(writeEps(out))
        out
    }

    // ---------- tuning ----------

    fun tuneArchive(ctx: Context, st: Station) {
        ctx.applicationContext.getSharedPreferences("channels", Context.MODE_PRIVATE).edit().putString("last", st.key).apply()
        tune(ctx, st, archiveEps(st), "You are listening to the ${st.name} channel.")
    }

    fun tuneFav(ctx: Context) {
        val eps = Store.favorites.toList()
        if (eps.isEmpty()) { status = "Nothing saved yet. Tap the heart while an episode plays."; return }
        tune(ctx, saved, eps, "You are listening to your saved episodes.")
    }

    fun tuneMix(ctx: Context) = tune(ctx, mix, all, "Surprise me. Here is something from the archives.")

    fun tuneDecade(ctx: Context, d: Int) =
        tune(ctx, decade(d), all.filter { (it.date.take(4).toIntOrNull() ?: -1) / 10 * 10 == d }, "You are listening to the ${d}s.")

    fun tuneToday(ctx: Context) {
        scope.launch {
            building = "On this day"
            val eps = todayEps()
            building = null
            tune(ctx, todayStation, eps, "On this day. Shows first aired around today's date.")
        }
    }

    fun tuneSite(ctx: Context, genre: String) {
        scope.launch {
            building = genre
            val eps = try { siteEps(ctx.applicationContext, genre) } catch (e: Exception) { emptyList() }
            building = null
            tune(ctx, siteStation(genre), eps, "You are listening to the $genre station.")
        }
    }

    fun cycle(ctx: Context, dir: Int) {
        val l = stations
        if (l.isEmpty()) return
        val i = l.indexOfFirst { it.key == current?.key }
        tuneArchive(ctx, l[if (i < 0) 0 else (i + dir + l.size) % l.size])
    }

    /** Play button: pause or resume if a channel is on, otherwise tune the selected channel. */
    fun play(ctx: Context) {
        if (Playback.channelMode && Playback.hasMedia) { Playback.toggle(); return }
        val st = current ?: stations.firstOrNull() ?: return
        if (current?.key == st.key && lastEps.isNotEmpty()) tune(ctx, st, lastEps, lastLine) else tuneArchive(ctx, st)
    }

    fun tune(ctx: Context, st: Station, eps: List<Episode>, line: String) {
        val app = ctx.applicationContext
        current = st
        status = null
        if (eps.size < 3) { status = "Not enough episodes for ${st.name} yet."; return }
        lastEps = eps
        lastLine = line
        main.removeCallbacks(fallback)
        pending = null
        val day = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val s = Sched.build(if (st.key == "today") st.key + day else st.key, eps)
        sched = s
        Playback.artFor = { ep -> art(app, st, ep.series) }
        Playback.onChannelNeedsMore = { topUp() }
        val start = {
            // Each episode plays from its beginning: the clock only decides which one comes first.
            val (i, _) = s.locate(System.currentTimeMillis() / 1000)
            val n = minOf(10, s.eps.size)
            next = (i + n) % s.eps.size
            Playback.playChannel(List(n) { s.eps[(i + it) % s.eps.size] }, 0L)
        }
        val t = tts
        if (ttsReady && t != null) {
            pending = start
            Playback.pause()
            t.speak(line, TextToSpeech.QUEUE_FLUSH, null, "announce")
            main.postDelayed(fallback, 6000)
        } else {
            start()
        }
    }

    private fun startPending() {
        main.removeCallbacks(fallback)
        val p = pending ?: return
        pending = null
        p()
    }

    private fun topUp() {
        val s = sched ?: return
        val from = next
        Playback.appendChannel(List(8) { s.eps[(from + it) % s.eps.size] })
        next = (from + 8) % s.eps.size
    }

    private fun initTts(app: Context) {
        tts = TextToSpeech(app) { st ->
            val t = tts
            if (st == TextToSpeech.SUCCESS && t != null) {
                t.setLanguage(Locale.US)
                t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) { }
                    override fun onDone(id: String?) { main.post { startPending() } }
                    @Suppress("OVERRIDE_DEPRECATION")
                    override fun onError(id: String?) { main.post { startPending() } }
                })
                ttsReady = true
            }
        }
    }

    // ---------- lock-screen artwork ----------

    fun art(ctx: Context, st: Station, series: String): ByteArray = artCache.getOrPut(st.key + "|" + series + "|" + Store.bwCovers) {
        val sz = 256
        // in the black and white looks the card is grey too
        val grey = (st.color.red * 0.299f + st.color.green * 0.587f + st.color.blue * 0.114f).coerceIn(0f, 1f)
        val (r, g, b) = if (Store.bwCovers) Triple(grey, grey, grey) else Triple(st.color.red, st.color.green, st.color.blue)
        val color = android.graphics.Color.argb(255, (r * 255).toInt(), (g * 255).toInt(), (b * 255).toInt())
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.drawColor(BG)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(sz / 2f, sz * 0.38f, sz * 0.7f, (color and 0x00FFFFFF) or 0x66000000, BG, Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, sz.toFloat(), sz.toFloat(), p)
        ContextCompat.getDrawable(ctx, iconRes(ctx, st.icon))?.mutate()?.let { d ->
            d.setTint(color)
            d.setBounds(sz / 2 - 44, 36, sz / 2 + 44, 124)
            d.draw(cv)
        }
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        tp.color = 0xFFF5F5F7.toInt()
        tp.textSize = 24f
        tp.typeface = Typeface.DEFAULT_BOLD
        val text = series.ifBlank { st.name }
        val lay = StaticLayout.Builder.obtain(text, 0, text.length, tp, sz - 40)
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(3).build()
        cv.save()
        cv.translate(20f, 140f)
        lay.draw(cv)
        cv.restore()
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
        out.toByteArray()
    }
}
