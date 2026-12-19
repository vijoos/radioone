package com.radioechoes.app

import android.app.Application
import android.app.DownloadManager
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Everything the app remembers: favourites, history, playlists, resume positions, downloads, settings. */
object Store {
    private lateinit var app: Application
    private lateinit var sp: SharedPreferences

    val favorites = mutableStateListOf<Episode>()
    val favSeries = mutableStateListOf<String>()

    /** Saved moments in episodes (newest first). */
    val bookmarks = mutableStateListOf<Bookmark>()

    /** Addresses of the podcast feeds you removed from the list (they stay out until you restore them). */
    val removedFeeds = mutableStateListOf<String>()

    /** Addresses of the podcast feeds you follow, and of the ones you added yourself. */
    val followedFeeds = mutableStateListOf<String>()
    val customFeeds = mutableStateListOf<String>()

    /** Addresses of the last six live stations you picked, most recent first (the order of the Live row on Home). */
    val recentStations = mutableStateListOf<String>()

    /** Addresses of the live stations marked with a star (shown at the top of the live list). */
    val favStations = mutableStateListOf<String>()
    val history = mutableStateListOf<Episode>()
    val downloads = mutableStateListOf<DownloadEntry>()
    val playlists = mutableStateListOf<Playlist>()
    val played = mutableStateMapOf<Int, Boolean>()

    /** See ThemeCore: 9 = black and white, light (the default), 10 = black and white, dark, 0 = match my phone, and the coloured looks. */
    var themeMode by mutableIntStateOf(ThemeCore.MONO_LIGHT)
        private set
    var textScale by mutableFloatStateOf(1f)
        private set

    /** Which set of genre pictures to show: 0 Illustrated, 1 Anime, 2 Noir, 3 Cinematic. */
    var genreStyle by mutableIntStateOf(0)
        private set

    /** When on, episodes marked played are left out of show and podcast lists (they stay in History and Favourites). */
    var hidePlayed by mutableStateOf(false)
        private set

    fun changeHidePlayed(on: Boolean) {
        hidePlayed = on
        sp.edit().putBoolean("hidePlayed", on).apply()
    }

    fun init(a: Application) {
        app = a
        sp = a.getSharedPreferences("radioechoes", Context.MODE_PRIVATE)
        hidePlayed = sp.getBoolean("hidePlayed", false)
        favorites.addAll(readEpisodes("fav"))
        history.addAll(readEpisodes("hist"))
        val savedTheme = if (sp.contains("theme")) sp.getInt("theme", ThemeCore.MONO_LIGHT) else null
        val savedVersion = sp.getInt("themeVer", 0)
        themeMode = ThemeCore.migrate(savedTheme, savedVersion)
        if (savedVersion < ThemeCore.VERSION || savedTheme != themeMode) {
            sp.edit().putInt("theme", themeMode).putInt("themeVer", ThemeCore.VERSION).apply()
        }
        genreStyle = sp.getInt("genreStyle", 0).coerceIn(0, 3)
        textScale = sp.getFloat("textScale", 1f)
        sp.getString("played", "").orEmpty().split(',').mapNotNull { it.toIntOrNull() }.forEach { played[it] = true }
        try {
            val arr = JSONArray(sp.getString("favSeries", "[]"))
            for (i in 0 until arr.length()) favSeries.add(arr.getString(i))
        } catch (e: Exception) { }
        try {
            val arr = JSONArray(sp.getString("bookmarks", "[]"))
            for (i in 0 until arr.length()) bookmarks.add(Backup.bookmarkFrom(arr.getJSONObject(i)))
        } catch (e: Exception) { }
        try {
            val arr = JSONArray(sp.getString("removedFeeds", "[]"))
            for (i in 0 until arr.length()) removedFeeds.add(arr.getString(i))
        } catch (e: Exception) { }
        try {
            val arr = JSONArray(sp.getString("followedFeeds", "[]"))
            for (i in 0 until arr.length()) followedFeeds.add(arr.getString(i))
        } catch (e: Exception) { }
        try {
            val arr = JSONArray(sp.getString("customFeeds", "[]"))
            for (i in 0 until arr.length()) customFeeds.add(arr.getString(i))
        } catch (e: Exception) { }
        try {
            val arr = JSONArray(sp.getString("recentStations", "[]"))
            for (i in 0 until arr.length()) recentStations.add(arr.getString(i))
        } catch (e: Exception) { }
        try {
            val arr = JSONArray(sp.getString("favStations", "[]"))
            for (i in 0 until arr.length()) favStations.add(arr.getString(i))
        } catch (e: Exception) { }
        try {
            val arr = JSONArray(sp.getString("downloads", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                downloads.add(DownloadEntry(episodeFrom(o.getJSONObject("ep")), o.getLong("dm"), o.getString("path"), o.optBoolean("done")))
            }
        } catch (e: Exception) { }
        try {
            val arr = JSONArray(sp.getString("playlists", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val eps = o.getJSONArray("eps")
                playlists.add(Playlist(o.getString("name"), (0 until eps.length()).map { episodeFrom(eps.getJSONObject(it)) }))
            }
        } catch (e: Exception) { }
        reconcileDownloads()
    }

    // ---------- settings ----------

    fun chooseGenreStyle(style: Int) {
        genreStyle = style.coerceIn(0, 3)
        sp.edit().putInt("genreStyle", genreStyle).apply()
    }

    fun setTheme(mode: Int) {
        themeMode = mode
        sp.edit().putInt("theme", mode).apply()
    }

    fun changeTextScale(scale: Float) {
        textScale = scale
        sp.edit().putFloat("textScale", scale).apply()
    }

    // ---------- json helpers ----------

    private fun episodeJson(e: Episode) = Backup.episodeJson(e)

    private fun episodeFrom(o: JSONObject) = Backup.episodeFrom(o)

    private fun readEpisodes(key: String): List<Episode> = try {
        val a = JSONArray(sp.getString(key, "[]"))
        (0 until a.length()).map { episodeFrom(a.getJSONObject(it)) }
    } catch (e: Exception) {
        emptyList()
    }

    private fun writeEpisodes(key: String, list: List<Episode>) {
        val a = JSONArray()
        list.forEach { a.put(episodeJson(it)) }
        sp.edit().putString(key, a.toString()).apply()
    }

    // ---------- backup ----------

    fun exportAll(): String = Backup.export(
        favorites.toList(), favSeries.toList(), playlists.toList(), played.keys.toList(), favStations.toList(),
        bookmarks.toList(), followedFeeds.toList(), customFeeds.toList(), recentStations.toList(), removedFeeds.toList()
    )

    /** Adds everything from a backup file to this phone's library. Returns a message to show. */
    fun importAll(text: String): String {
        val d = try { Backup.parse(text) } catch (e: Exception) { return "That file is not a RadioEchoes backup" }
        val favBefore = favorites.size
        val fav = Backup.mergeEpisodes(favorites.toList(), d.favorites)
        favorites.clear()
        favorites.addAll(fav)
        writeEpisodes("fav", favorites)
        d.favSeries.forEach { if (!favSeries.contains(it)) favSeries.add(it) }
        val fs = JSONArray()
        favSeries.forEach { fs.put(it) }
        sp.edit().putString("favSeries", fs.toString()).apply()
        val pl = Backup.mergePlaylists(playlists.toList(), d.playlists)
        playlists.clear()
        playlists.addAll(pl)
        writePlaylists()
        d.played.forEach { played[it] = true }
        sp.edit().putString("played", played.keys.joinToString(",")).apply()
        val stationsBefore = favStations.size
        d.favStations.forEach { if (!favStations.contains(it)) favStations.add(it) }
        if (favStations.size != stationsBefore) {
            saveFavStations()
            LiveStations.reorder()
        }
        val bmBefore = bookmarks.size
        BookmarkCore.missing(bookmarks.toList(), d.bookmarks).forEach { bookmarks.add(it) }
        if (bookmarks.size != bmBefore) saveBookmarks()
        val followBefore = followedFeeds.size
        d.followedFeeds.forEach {
            if (!followedFeeds.contains(it)) {
                followedFeeds.add(it)
                Podcasts.setSeenNow(it)
            }
        }
        d.customFeeds.forEach { if (!customFeeds.contains(it)) customFeeds.add(it) }
        saveStrings("followedFeeds", followedFeeds)
        saveStrings("customFeeds", customFeeds)
        d.recentStations.forEach { if (!recentStations.contains(it) && recentStations.size < 6) recentStations.add(it) }
        saveStrings("recentStations", recentStations)
        d.removedFeeds.forEach { if (!removedFeeds.contains(it)) removedFeeds.add(it) }
        saveStrings("removedFeeds", removedFeeds)
        return "Loaded ${favorites.size - favBefore} new favourites, ${favStations.size - stationsBefore} favourite stations, " +
            "${bookmarks.size - bmBefore} bookmarks, ${followedFeeds.size - followBefore} followed podcasts, " +
            "${d.playlists.size} playlists and ${d.played.size} played marks"
    }

    // ---------- favourites ----------

    fun isFavorite(id: Int) = favorites.any { it.id == id }

    fun toggleFavorite(ep: Episode) {
        val i = favorites.indexOfFirst { it.id == ep.id }
        if (i >= 0) favorites.removeAt(i) else favorites.add(0, ep)
        writeEpisodes("fav", favorites)
    }

    /** Remembers that a live station was just picked: it goes to the front of the recent list (six at most). */
    fun noteStation(url: String) {
        if (url.isBlank()) return
        recentStations.remove(url)
        recentStations.add(0, url)
        while (recentStations.size > 6) recentStations.removeAt(recentStations.lastIndex)
        val a = JSONArray()
        recentStations.forEach { a.put(it) }
        sp.edit().putString("recentStations", a.toString()).apply()
    }

    // ---------- bookmarks and podcasts ----------

    fun addBookmark(ep: Episode, posMs: Long) {
        val n = BookmarkCore.add(bookmarks.toList(), ep, posMs, System.currentTimeMillis())
        bookmarks.clear()
        bookmarks.addAll(n)
        saveBookmarks()
    }

    fun removeBookmark(b: Bookmark) {
        bookmarks.remove(b)
        saveBookmarks()
    }

    private fun saveBookmarks() {
        val a = JSONArray()
        bookmarks.forEach { a.put(Backup.bookmarkJson(it)) }
        sp.edit().putString("bookmarks", a.toString()).apply()
    }

    private fun saveStrings(key: String, list: List<String>) {
        val a = JSONArray()
        list.forEach { a.put(it) }
        sp.edit().putString(key, a.toString()).apply()
    }

    fun isFollowing(url: String) = followedFeeds.contains(url)

    /** Follows or un-follows a podcast; returns true when it is followed now. */
    fun toggleFollow(url: String): Boolean {
        val now = if (followedFeeds.contains(url)) { followedFeeds.remove(url); false } else { followedFeeds.add(0, url); true }
        saveStrings("followedFeeds", followedFeeds)
        return now
    }

    /** Takes a podcast out of the list for good (it is also un-followed); [restoreRemovedFeeds] brings them all back. */
    fun removeFeed(url: String) {
        if (!removedFeeds.contains(url)) removedFeeds.add(url)
        followedFeeds.remove(url)
        customFeeds.remove(url)
        saveStrings("removedFeeds", removedFeeds)
        saveStrings("followedFeeds", followedFeeds)
        saveStrings("customFeeds", customFeeds)
    }

    fun restoreRemovedFeeds() {
        removedFeeds.clear()
        saveStrings("removedFeeds", removedFeeds)
    }

    fun addCustomFeed(url: String) {
        if (customFeeds.contains(url)) return
        customFeeds.add(0, url)
        saveStrings("customFeeds", customFeeds)
    }

    fun isFavStation(url: String) = favStations.contains(url)

    fun toggleFavStation(url: String) {
        if (favStations.contains(url)) favStations.remove(url) else favStations.add(0, url)
        saveFavStations()
        LiveStations.reorder()
    }

    private fun saveFavStations() {
        val a = JSONArray()
        favStations.forEach { a.put(it) }
        sp.edit().putString("favStations", a.toString()).apply()
    }

    fun toggleFavSeries(name: String) {
        if (favSeries.contains(name)) favSeries.remove(name) else favSeries.add(0, name)
        val a = JSONArray()
        favSeries.forEach { a.put(it) }
        sp.edit().putString("favSeries", a.toString()).apply()
    }

    // ---------- history, played marks & resume ----------

    /** Covers (shows, stations, genre pictures, the lock screen) are drawn in black and white only in the black and white looks. */
    val bwCovers: Boolean get() = ThemeCore.isMono(themeMode)

    /** Empties the History list. Resume points and played marks are left alone. */
    fun clearHistory() {
        history.clear()
        writeEpisodes("hist", history)
    }

    fun addHistory(ep: Episode) {
        history.removeAll { it.id == ep.id }
        history.add(0, ep)
        while (history.size > 100) history.removeAt(history.lastIndex)
        writeEpisodes("hist", history)
    }

    fun position(id: Int): Long = sp.getLong("p$id", 0L)

    /** Changes whenever Continue listening is trimmed, so screens showing it update. */
    var resumeTick by mutableIntStateOf(0)

    fun clearResume(id: Int) {
        sp.edit().putLong("p$id", 0L).apply()
        resumeTick++
    }

    fun clearAllResume() {
        val e = sp.edit()
        history.forEach { e.putLong("p${it.id}", 0L) }
        e.apply()
        resumeTick++
    }

    fun isPlayed(id: Int): Boolean = played.containsKey(id)

    fun setPlayed(id: Int, value: Boolean) {
        if (value) played[id] = true else played.remove(id)
        sp.edit().putString("played", played.keys.joinToString(",")).apply()
    }

    fun savePosition(id: Int, pos: Long, dur: Long) {
        val finished = dur > 0 && pos > dur - 15_000
        sp.edit().putLong("p$id", if (finished || pos < 5_000) 0L else pos).apply()
        if (finished && !isPlayed(id)) setPlayed(id, true)
    }

    fun markFinished(id: Int) {
        sp.edit().putLong("p$id", 0L).apply()
        if (!isPlayed(id)) setPlayed(id, true)
    }

    // ---------- playlists ----------

    private fun writePlaylists() {
        val a = JSONArray()
        playlists.forEach { p ->
            val eps = JSONArray()
            p.eps.forEach { eps.put(episodeJson(it)) }
            a.put(JSONObject().put("name", p.name).put("eps", eps))
        }
        sp.edit().putString("playlists", a.toString()).apply()
    }

    fun createPlaylist(name: String): Boolean {
        val n = name.trim()
        if (n.isEmpty() || playlists.any { it.name.equals(n, ignoreCase = true) }) return false
        playlists.add(Playlist(n, emptyList()))
        writePlaylists()
        return true
    }

    fun addToPlaylist(name: String, ep: Episode) {
        val i = playlists.indexOfFirst { it.name.equals(name.trim(), ignoreCase = true) }
        if (i < 0) return
        val p = playlists[i]
        if (p.eps.any { it.id == ep.id }) return
        playlists[i] = p.copy(eps = p.eps + ep)
        writePlaylists()
    }

    fun removeFromPlaylist(name: String, id: Int) {
        val i = playlists.indexOfFirst { it.name == name }
        if (i < 0) return
        val p = playlists[i]
        playlists[i] = p.copy(eps = p.eps.filter { it.id != id })
        writePlaylists()
    }

    fun deletePlaylist(name: String) {
        playlists.removeAll { it.name == name }
        writePlaylists()
    }

    // ---------- downloads ----------

    private fun writeDownloads() {
        val a = JSONArray()
        downloads.forEach {
            a.put(JSONObject().put("ep", episodeJson(it.ep)).put("dm", it.dmId).put("path", it.path).put("done", it.done))
        }
        sp.edit().putString("downloads", a.toString()).apply()
    }

    fun localFile(id: Int): File? {
        val d = downloads.firstOrNull { it.ep.id == id && it.done } ?: return null
        val f = File(d.path)
        return if (f.exists() && f.length() > 0) f else null
    }

    fun downloadBytes(): Long {
        var total = 0L
        for (d in downloads) {
            if (!d.done) continue
            val f = File(d.path)
            if (f.exists()) total += f.length()
        }
        return total
    }

    suspend fun download(ep: Episode): String {
        if (downloads.any { it.ep.id == ep.id }) return "Already downloaded or downloading"
        val mp3 = (if (ep.url.isNotBlank()) ep.url else withContext(Dispatchers.IO) { Site.resolveMp3(ep.id) }) ?: return "Could not find the audio file"
        val safe = ep.title.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().take(60).ifBlank { "episode" }
        val rel = "RadioEchoes/${ep.id}_$safe.mp3"
        val dm = app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val req = DownloadManager.Request(Uri.parse(mp3))
            .setTitle(ep.title)
            .setDescription(ep.series)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(app, Environment.DIRECTORY_MUSIC, rel)
            .addRequestHeader("User-Agent", Site.UA)
        val dmId = dm.enqueue(req)
        val dir = app.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
        val path = File(dir, rel).absolutePath
        downloads.add(0, DownloadEntry(ep, dmId, path, false))
        writeDownloads()
        return "Downloading… (see the notification)"
    }

    fun removeDownload(entry: DownloadEntry) {
        try {
            (app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).remove(entry.dmId)
        } catch (e: Exception) { }
        try { File(entry.path).delete() } catch (e: Exception) { }
        downloads.removeAll { it.dmId == entry.dmId }
        writeDownloads()
    }

    /** Removes every finished download that matches [test]. */
    fun removeDownloads(test: (DownloadEntry) -> Boolean) {
        for (d in downloads.filter { it.done && test(it) }) removeDownload(d)
    }

    /** Checks Android's download manager and updates our list. */
    fun reconcileDownloads() {
        if (downloads.none { !it.done }) return
        val dm = app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        for (entry in downloads.toList()) {
            if (entry.done) continue
            var status = -1
            try {
                val c = dm.query(DownloadManager.Query().setFilterById(entry.dmId))
                if (c.moveToFirst()) status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                c.close()
            } catch (e: Exception) { }
            val i = downloads.indexOfFirst { it.dmId == entry.dmId }
            if (i < 0) continue
            when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> downloads[i] = entry.copy(done = true)
                DownloadManager.STATUS_FAILED, -1 -> downloads.removeAt(i)
                else -> { }
            }
        }
        writeDownloads()
    }
}
