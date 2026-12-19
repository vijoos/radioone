package com.radioechoes.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.net.ConnectivityManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Podcasts: the built-in list (assets/podcasts.csv) plus the feeds you added, reading a feed when it is opened,
 * remembering which feeds did not work, and finding new episodes of the ones you follow.
 */
object Podcasts {
    private var app: Context? = null
    private var builtIn: List<PodcastInfo> = emptyList()
    private var refreshedAt = 0L
    private const val MAX_FEED_BYTES = 8_000_000
    private const val REFRESH_EVERY_MS = 30L * 60 * 1000
    private const val FOLLOW_LIMIT = 40
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    /** True once the built-in list has been read. */
    var ready by mutableStateOf(false)
        private set

    /** Goes up when a feed is marked as not working, so lists redraw. */
    var failedTick by mutableIntStateOf(0)
        private set

    /** How many new episodes each followed feed has (feed address to count). */
    val newCounts = mutableStateMapOf<String, Int>()

    /** The newest new episodes of all followed feeds, newest first. */
    val newEpisodes = mutableStateListOf<Episode>()

    fun init(ctx: Context) {
        app = ctx.applicationContext
    }

    private fun prefs() = app?.getSharedPreferences("podcasts", Context.MODE_PRIVATE)

    fun load() {
        if (ready) return
        val a = app ?: return
        builtIn = try {
            PodcastCore.parseList(a.assets.open("podcasts.csv").bufferedReader().use { it.readText() })
        } catch (e: Exception) {
            emptyList()
        }
        ready = true
    }

    /** Your own feeds first, then the built-in ones. */
    fun everything(): List<PodcastInfo> {
        val have = builtIn.map { it.url.lowercase() }.toSet()
        val gone = Store.removedFeeds.toSet()
        val mine = (Store.customFeeds + Store.followedFeeds).distinct().filter { it.lowercase() !in have && it !in gone }
            .map { PodcastInfo(nameOf(it), if (it in Store.customFeeds) "Added by you" else "", it) }
        return mine + builtIn.filter { it.url !in gone }
    }

    fun nameOf(url: String): String =
        prefs()?.getString("name:$url", null)
            ?: builtIn.firstOrNull { it.url.equals(url, ignoreCase = true) }?.name
            ?: PodcastCore.hostOf(url)

    fun isHidden(url: String): Boolean {
        failedTick // reading it makes the list redraw when a feed is marked
        return PodcastCore.isHidden(prefs()?.getLong("failed:$url", 0L) ?: 0L, System.currentTimeMillis())
    }

    fun hiddenCount(): Int = everything().count { isHidden(it.url) && !Store.isFollowing(it.url) }

    fun totalNew(): Int = newCounts.values.sum()

    /** Reads a feed from the web. A feed that cannot be read is marked, and is then left out of the list for a week. */
    suspend fun fetch(url: String): PodFeed = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url(url)
                .header("User-Agent", Site.UA)
                .header("Accept", "application/rss+xml, application/xml, text/xml, */*")
                .build()
            val text = client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) throw IOException("The website answered ${r.code}")
                val body = r.body ?: throw IOException("The website sent nothing")
                if (body.contentLength() > MAX_FEED_BYTES) throw IOException("The feed is too large")
                body.string()
            }
            if (text.length > MAX_FEED_BYTES) throw IOException("The feed is too large")
            val feed = PodcastCore.parseFeed(text) ?: throw IOException("This is not a podcast feed")
            prefs()?.edit()?.remove("failed:$url")?.putString("name:$url", feed.title)?.apply()
            feed
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            prefs()?.edit()?.putLong("failed:$url", System.currentTimeMillis())?.apply()
            failedTick++
            throw e
        }
    }

    // ---------- removing podcasts ----------

    /** Takes a podcast out of the list for good. */
    fun remove(url: String) {
        Store.removeFeed(url)
        newCounts.remove(url)
        failedTick++
    }

    /** What the "check all podcasts" run is doing now (null when it is not running or was dismissed). */
    class CheckProgress(val done: Int, val total: Int, val removed: Int, val unsure: Int, val finished: Boolean, val note: String = "", val retry: Boolean = false, val fixed: Int = 0)

    var check by mutableStateOf<CheckProgress?>(null)
        private set
    private var checkJob: Job? = null

    private fun online(): Boolean = try {
        val cm = app?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        cm?.activeNetwork != null
    } catch (e: Exception) {
        true
    }

    /** Looks at one feed without keeping anything: does it work, is it gone, or can we not tell. */
    private suspend fun probe(url: String): FeedVerdict = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url(url)
                .header("User-Agent", Site.UA)
                .header("Accept", "application/rss+xml, application/xml, text/xml, */*")
                .build()
            client.newCall(req).execute().use { r ->
                val code = r.code
                if (code !in 200..299) return@use PodcastCore.judge(code, null, false)
                val body = r.body ?: return@use FeedVerdict.DEAD
                if (body.contentLength() > MAX_FEED_BYTES) return@use FeedVerdict.UNSURE
                val text = body.string()
                if (text.length > MAX_FEED_BYTES) FeedVerdict.UNSURE else PodcastCore.judge(code, PodcastCore.parseFeed(text), false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PodcastCore.judge(0, null, true)
        }
    }

    /**
     * Checks every podcast you do not follow, six at a time, and removes the ones that are gone or empty. Podcasts it could
     * not check (no connection, busy server) are left alone. Nothing is removed if there is no internet connection.
     */
    fun startCheck(scope: CoroutineScope) {
        if (check?.finished == false) return
        if (!online()) {
            check = CheckProgress(0, 0, 0, 0, true, "There is no internet connection, so nothing was checked.")
            return
        }
        val urls = everything().map { it.url }.filter { !Store.isFollowing(it) }
        check = CheckProgress(0, urls.size, 0, 0, false)
        checkJob = scope.launch {
            var done = 0
            var unsure = 0
            val dead = ArrayList<String>()
            val gate = Semaphore(6)
            try {
                coroutineScope {
                    urls.map { u ->
                        async {
                            gate.withPermit {
                                when (probe(u)) {
                                    FeedVerdict.DEAD -> dead.add(u)
                                    FeedVerdict.UNSURE -> unsure++
                                    FeedVerdict.OK -> { }
                                }
                                done++
                                check = CheckProgress(done, urls.size, dead.size, unsure, false)
                            }
                        }
                    }.awaitAll()
                }
            } catch (e: CancellationException) {
                check = null
                throw e
            }
            // if almost everything was unsure the connection was probably bad: remove nothing
            val reliable = urls.size - unsure >= urls.size / 2
            if (reliable) dead.forEach { Store.removeFeed(it) }
            failedTick++
            val note = when {
                !reliable -> "Many podcasts could not be reached, so nothing was removed. Try again with a better connection."
                dead.isEmpty() && unsure == 0 -> "All podcasts answered; none needed removing."
                else -> ""
            }
            check = CheckProgress(urls.size, urls.size, if (reliable) dead.size else 0, unsure, true, note)
        }
    }

    // ---------- trying failed feeds again ----------

    private fun isMetered(): Boolean = try {
        (app?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager)?.isActiveNetworkMetered == true
    } catch (e: Exception) {
        false
    }

    /** Looks at each of [urls] again: a feed that answers is no longer marked as failed. Returns how many work again. */
    private suspend fun retryUrls(urls: List<String>, onProgress: (done: Int, fixed: Int) -> Unit = { _, _ -> }): Int {
        var fixed = 0
        var done = 0
        val gate = Semaphore(6)
        coroutineScope {
            urls.map { u ->
                async {
                    gate.withPermit {
                        when (probe(u)) {
                            FeedVerdict.OK -> { prefs()?.edit()?.remove("failed:$u")?.apply(); fixed++ }
                            FeedVerdict.DEAD -> prefs()?.edit()?.putLong("failed:$u", System.currentTimeMillis())?.apply()
                            FeedVerdict.UNSURE -> { }
                        }
                        done++
                        onProgress(done, fixed)
                    }
                }
            }.awaitAll()
        }
        failedTick++
        return fixed
    }

    /** The "Try them again now" button: every feed marked as failed gets another chance. Nothing is removed. */
    fun startRetry(scope: CoroutineScope) {
        if (check?.finished == false) return
        if (!online()) {
            check = CheckProgress(0, 0, 0, 0, true, "There is no internet connection, so nothing was tried.", retry = true)
            return
        }
        val urls = PodcastCore.failedUrls(prefs()?.all?.keys.orEmpty())
        if (urls.isEmpty()) {
            check = CheckProgress(0, 0, 0, 0, true, "No podcast is marked as failed.", retry = true)
            return
        }
        check = CheckProgress(0, urls.size, 0, 0, false, retry = true)
        checkJob = scope.launch {
            try {
                val fixed = retryUrls(urls) { d, f -> check = CheckProgress(d, urls.size, 0, 0, false, retry = true, fixed = f) }
                check = CheckProgress(urls.size, urls.size, 0, 0, true, retry = true, fixed = fixed)
            } catch (e: CancellationException) {
                check = null
                throw e
            }
        }
    }

    /**
     * Once, in version 3.4: every podcast marked as failed (and not followed) is taken out of the list, so the dead ones are gone
     * without checking them again. Restore (at the foot of the podcast list) brings any of them back.
     */
    fun purgeFailedOnce() {
        val p = prefs() ?: return
        if (p.getBoolean("purged34", false)) return
        p.edit().putBoolean("purged34", true).apply()
        val urls = PodcastCore.failedUrls(p.all.keys).filter { !Store.isFollowing(it) }
        urls.forEach { Store.removeFeed(it); newCounts.remove(it) }
        failedTick++
    }

    /** The quiet weekly retry: when the app opens on an unmetered connection, feeds marked as failed get another chance. */
    suspend fun autoRetry() {
        val p = prefs() ?: return
        val now = System.currentTimeMillis()
        if (!PodcastCore.autoRetryDue(p.getLong("autoRetryAt", 0L), now)) return
        if (!online() || isMetered()) return
        p.edit().putLong("autoRetryAt", now).apply()
        val urls = PodcastCore.failedUrls(p.all.keys)
        if (urls.isNotEmpty()) retryUrls(urls)
    }

    /** "Remove them": takes every podcast that is marked as failed (and not followed) out of the list; Restore brings them back. */
    fun removeFailed() {
        val urls = PodcastCore.failedUrls(prefs()?.all?.keys.orEmpty()).filter { !Store.isFollowing(it) }
        urls.forEach { Store.removeFeed(it); newCounts.remove(it) }
        failedTick++
        check = CheckProgress(0, 0, urls.size, 0, true)
    }

    fun stopCheck() {
        checkJob?.cancel()
        checkJob = null
        check = null
    }

    fun dismissCheck() {
        if (check?.finished == true) check = null
    }

    // ---------- following and new episodes ----------

    private fun lastSeen(url: String): Long = prefs()?.getLong("seen:$url", 0L) ?: 0L

    private fun setSeen(url: String, ms: Long) {
        prefs()?.edit()?.putLong("seen:$url", ms)?.apply()
        newCounts.remove(url)
    }

    /** Used when feeds arrive from a backup: only episodes from now on count as new. */
    fun setSeenNow(url: String) = setSeen(url, System.currentTimeMillis())

    /** Follows or un-follows. A feed just followed counts only episodes from now on as new. Returns true if followed now. */
    fun toggleFollow(url: String, feed: PodFeed?): Boolean {
        val now = Store.toggleFollow(url)
        if (now) {
            val newest = if (feed != null) PodcastCore.newestMs(feed.episodes) else 0L
            setSeen(url, if (newest > 0) newest else System.currentTimeMillis())
        } else {
            newCounts.remove(url)
            val name = nameOf(url)
            newEpisodes.removeAll { it.series == name }
        }
        return now
    }

    /** Called when a feed is opened: what is on screen has been seen. */
    fun opened(url: String, feed: PodFeed) {
        if (!Store.isFollowing(url)) return
        val newest = PodcastCore.newestMs(feed.episodes)
        setSeen(url, if (newest > 0) newest else System.currentTimeMillis())
        newEpisodes.removeAll { it.series == feed.title }
    }

    /** Looks at every followed feed (at most every half hour unless [force]) and notes the episodes newer than last seen. */
    suspend fun refreshFollowed(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - refreshedAt < REFRESH_EVERY_MS) return
        val urls = Store.followedFeeds.toList().take(FOLLOW_LIMIT)
        if (urls.isEmpty()) return
        refreshedAt = now
        val counts = HashMap<String, Int>()
        val found = ArrayList<Episode>()
        for (u in urls) {
            try {
                val feed = fetch(u)
                val fresh = PodcastCore.newer(feed.episodes, lastSeen(u))
                if (fresh.isNotEmpty()) {
                    counts[u] = fresh.size
                    found.addAll(fresh.take(5).map { PodcastCore.toEpisode(feed, it) })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // a feed that does not answer is skipped
            }
            delay(150)
        }
        newCounts.clear()
        newCounts.putAll(counts)
        newEpisodes.clear()
        newEpisodes.addAll(found.sortedByDescending { it.date }.take(60))
    }
}
