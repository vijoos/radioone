package com.radioechoes.app

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Public-domain pictures from Wikimedia Commons for shows that have no cover. Each show is looked up once; a picture
 * that was found is saved on the phone (with its credit), and a show with no match is not asked about again for 14 days.
 */
object CommonsArt {
    class Found(val path: String, val credit: String, val pageUrl: String)

    private sealed interface Outcome {
        class Hit(val found: Found) : Outcome
        object Miss : Outcome
        object Failed : Outcome
    }

    /** Goes up when a picture arrives, so screens showing artwork redraw. */
    var tick by mutableIntStateOf(0)
        private set

    private const val RETRY_MS = 14L * 24 * 3600 * 1000
    private const val AGENT = "RadioEchoes/2.6 (personal Android app; old time radio player)"
    private val lock = Mutex()
    private val memory = HashMap<String, Found>()
    private val checkedDisk = HashSet<String>()
    private val askedThisSession = HashSet<String>()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("commons", Context.MODE_PRIVATE)

    fun key(series: String): String = CommonsParse.norm(CommonsParse.cleanName(series))

    /** The saved picture for a show, or null. Never touches the network. */
    fun cached(ctx: Context, series: String): Found? {
        val k = key(series)
        if (k.isEmpty()) return null
        memory[k]?.let { return it }
        if (!checkedDisk.add(k)) return null
        val raw = prefs(ctx).getString(k, null) ?: return null
        val p = raw.split('\t')
        if (p.size >= 4 && p[0] == "ok" && File(p[1]).exists()) {
            val f = Found(p[1], p[2], p[3])
            memory[k] = f
            return f
        }
        return null
    }

    /** Looks the show up on Commons unless that was already done (found, or not found within the last 14 days). */
    suspend fun ensure(ctx: Context, series: String) {
        if (!CommonsParse.searchable(series)) return
        val app = ctx.applicationContext
        val k = key(series)
        if (cached(app, series) != null) return
        val raw = prefs(app).getString(k, null)
        if (raw != null && raw.startsWith("none\t")) {
            val at = raw.substringAfter('\t').toLongOrNull() ?: 0L
            if (System.currentTimeMillis() - at < RETRY_MS) return
        }
        if (!askedThisSession.add(k)) return
        lock.withLock {
            val outcome = withContext(Dispatchers.IO) {
                try {
                    lookup(app, series, k)
                } catch (e: Exception) {
                    Outcome.Failed
                }
            }
            when (outcome) {
                is Outcome.Hit -> {
                    memory[k] = outcome.found
                    val f = outcome.found
                    prefs(app).edit().putString(k, "ok\t${f.path}\t${f.credit}\t${f.pageUrl}").apply()
                    tick++
                }
                Outcome.Miss -> prefs(app).edit().putString(k, "none\t" + System.currentTimeMillis()).apply()
                Outcome.Failed -> askedThisSession.remove(k)
            }
            delay(400)
        }
    }

    private fun get(url: String, maxBytes: Int): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            c.setRequestProperty("User-Agent", AGENT)
            if (c.responseCode != 200) throw java.io.IOException("HTTP ${c.responseCode}")
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            c.inputStream.use { ins ->
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > maxBytes) throw java.io.IOException("too large")
                }
            }
            return out.toByteArray()
        } finally {
            c.disconnect()
        }
    }

    private fun lookup(app: Context, series: String, k: String): Outcome {
        val json = String(get(CommonsParse.searchUrl(series), 1_000_000), Charsets.UTF_8)
        val pick = CommonsParse.pick(json, series) ?: return Outcome.Miss
        val bytes = get(pick.thumbUrl, 3_000_000)
        if (bytes.size < 2_000) return Outcome.Miss
        val dir = File(app.filesDir, "commons")
        dir.mkdirs()
        val file = File(dir, Integer.toHexString(k.hashCode()) + ".img")
        file.writeBytes(bytes)
        return Outcome.Hit(Found(file.absolutePath, pick.credit, pick.pageUrl))
    }
}

/** The saved Commons picture for [series] (looked up in the background the first time), or null. */
@Composable
fun rememberCommons(series: String, enabled: Boolean): CommonsArt.Found? {
    val ctx = LocalContext.current.applicationContext
    LaunchedEffect(series, enabled) { if (enabled) CommonsArt.ensure(ctx, series) }
    return remember(CommonsArt.tick, series, enabled) { if (enabled) CommonsArt.cached(ctx, series) else null }
}
