package com.radioechoes.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * The live radio stations bundled with the app (assets/stations.csv), read once, with the results of the
 * "Check stations" button (or of a station that played) laid over them.
 */
object LiveStations {
    var all by mutableStateOf<List<LiveStation>>(emptyList())
        private set
    private var base: List<LiveStation> = emptyList()
    private var health: Map<String, Boolean> = emptyMap()
    private var appCtx: Context? = null

    /** How many stations differ from the list that came with the app (shown with a "Clear check results" button). */
    var savedResults by mutableIntStateOf(0)
        private set

    private fun prefs() = appCtx?.getSharedPreferences("stations", Context.MODE_PRIVATE)

    /** Remembers which station was played last (it appears as a card on Home). */
    fun remember(url: String) {
        appCtx?.let { RadioTab.rememberLive(it, url) }
    }

    fun load(ctx: Context) {
        appCtx = ctx.applicationContext
        if (base.isNotEmpty()) return
        try {
            val text = ctx.assets.open("stations.csv").bufferedReader(Charsets.UTF_8).use { it.readText() }
            base = LiveParse.parse(text)
            health = readHealth()
            refresh()
        } catch (e: Exception) {
            // The list stays empty; the screen says so.
        }
    }

    private fun readHealth(): Map<String, Boolean> {
        val raw = prefs()?.getString("health", "").orEmpty()
        val out = HashMap<String, Boolean>()
        for (line in raw.lines()) {
            if (line.length > 3 && line[1] == '|') out[line.substring(2)] = line[0] == '1'
        }
        return out
    }

    private fun saveHealth() {
        val text = health.entries.joinToString("\n") { (if (it.value) "1|" else "0|") + it.key }
        prefs()?.edit()?.putString("health", text)?.apply()
    }

    private fun refresh() {
        all = LiveParse.withHealth(base, health)
        savedResults = health.count { (url, ok) -> base.firstOrNull { it.url == url }?.let { it.standby == ok } ?: false }
    }

    /** Applies a batch of check results (url -> responds) and keeps them. */
    fun applyResults(results: Map<String, Boolean>) {
        health = health + results
        saveHealth()
        refresh()
    }

    /** A station that was tuned in successfully is moved back among the working ones. */
    fun markResponding(url: String) {
        val s = all.firstOrNull { it.url == url } ?: return
        if (s.standby) applyResults(mapOf(url to true))
    }

    /** Goes back to the list as it came with the app. */
    fun clearResults() {
        health = emptyMap()
        saveHealth()
        refresh()
    }

    fun online(): Boolean {
        val cm = appCtx?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

/** The "Check stations" run: tries every station briefly, a few at a time, and greys or restores each one. */
object StationCheck {
    var running by mutableStateOf(false)
        private set
    var done by mutableIntStateOf(0)
        private set
    var total by mutableIntStateOf(0)
        private set
    var lastSummary by mutableStateOf<String?>(null)

    private var job: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(14, TimeUnit.SECONDS)
        .build()

    /** True when the station answered with audio within a few seconds. Blocking: call off the main thread. */
    private fun probe(url: String): Boolean = try {
        val req = Request.Builder().url(url)
            .header("User-Agent", "RadioEchoesPersonalApp/1.0 (family use)")
            .build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) {
                false
            } else {
                val buf = ByteArray(2048)
                var n = 0
                val input = r.body?.byteStream()
                while (input != null && n < buf.size) {
                    val k = input.read(buf, n, buf.size - n)
                    if (k < 0) break
                    n += k
                }
                LiveParse.looksAlive(r.header("Content-Type"), buf, n)
            }
        }
    } catch (e: Exception) {
        false
    }

    fun start() {
        if (running) return
        val stations = LiveStations.all
        if (stations.isEmpty()) return
        if (!LiveStations.online()) {
            lastSummary = "No internet connection, so the stations cannot be checked."
            return
        }
        running = true
        done = 0
        total = stations.size
        lastSummary = null
        job = scope.launch {
            val results = HashMap<String, Boolean>()
            val gate = Semaphore(6)
            val counter = AtomicInteger(0)
            try {
                withContext(Dispatchers.IO) {
                    stations.map { s ->
                        async {
                            gate.withPermit {
                                if (isActive) {
                                    val ok = probe(s.url)
                                    synchronized(results) { results[s.url] = ok }
                                }
                            }
                            done = counter.incrementAndGet()
                        }
                    }.awaitAll()
                }
            } finally {
                val snapshot = synchronized(results) { HashMap(results) }
                val finished = snapshot.size == stations.size
                if (snapshot.isNotEmpty()) LiveStations.applyResults(snapshot)
                val ok = snapshot.count { it.value }
                lastSummary = if (finished) {
                    "Checked ${stations.size} stations: $ok respond, ${snapshot.size - ok} do not."
                } else {
                    "Check stopped after ${snapshot.size} stations: $ok respond, ${snapshot.size - ok} do not."
                }
                running = false
            }
        }
    }

    fun cancel() {
        job?.cancel()
    }
}

/** A live station as something the player can play (it has no date, length or resume point). */
fun LiveStation.toEpisode(): Episode =
    Episode(id = id, title = title, series = "Live radio · $place", genre = artGenre, url = url)
