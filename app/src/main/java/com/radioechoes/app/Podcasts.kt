package com.radioechoes.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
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
        val mine = (Store.customFeeds + Store.followedFeeds).distinct().filter { it.lowercase() !in have }
            .map { PodcastInfo(nameOf(it), if (it in Store.customFeeds) "Added by you" else "", it) }
        return mine + builtIn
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
