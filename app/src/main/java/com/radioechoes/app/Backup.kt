package com.radioechoes.app

import org.json.JSONArray
import org.json.JSONObject

/** Saving and loading the personal library (favourites, favourite series, playlists, played marks) as one file. */
object Backup {
    class Data(
        val favorites: List<Episode>,
        val favSeries: List<String>,
        val playlists: List<Playlist>,
        val played: List<Int>,
        val favStations: List<String> = emptyList(),
        val bookmarks: List<Bookmark> = emptyList(),
        val followedFeeds: List<String> = emptyList(),
        val customFeeds: List<String> = emptyList(),
        val recentStations: List<String> = emptyList(),
        val removedFeeds: List<String> = emptyList()
    )

    fun bookmarkJson(b: Bookmark): JSONObject = JSONObject().put("ep", episodeJson(b.ep)).put("p", b.posMs).put("at", b.atMs)

    fun bookmarkFrom(o: JSONObject): Bookmark = Bookmark(episodeFrom(o.getJSONObject("ep")), o.optLong("p"), o.optLong("at"))

    fun episodeJson(e: Episode): JSONObject {
        val o = JSONObject()
            .put("id", e.id).put("t", e.title).put("s", e.series)
            .put("d", e.date).put("u", e.duration).put("z", e.size).put("g", e.genre).put("l", e.url)
        if (e.art.isNotBlank()) o.put("art", e.art)
        if (e.alts.isNotEmpty()) {
            val a = JSONArray()
            e.alts.forEach { a.put(it) }
            o.put("alts", a)
        }
        return o
    }

    fun episodeFrom(o: JSONObject): Episode {
        val alts = ArrayList<String>()
        val a = o.optJSONArray("alts")
        if (a != null) for (i in 0 until a.length()) alts.add(a.getString(i))
        return Episode(
            o.getInt("id"), o.optString("t"), o.optString("s"),
            o.optString("d"), o.optString("u"), o.optString("z"), o.optString("g"), o.optString("l"), alts, o.optString("art")
        )
    }

    fun export(
        favorites: List<Episode>,
        favSeries: List<String>,
        playlists: List<Playlist>,
        played: List<Int>,
        favStations: List<String> = emptyList(),
        bookmarks: List<Bookmark> = emptyList(),
        followedFeeds: List<String> = emptyList(),
        customFeeds: List<String> = emptyList(),
        recentStations: List<String> = emptyList(),
        removedFeeds: List<String> = emptyList()
    ): String {
        val root = JSONObject().put("app", "radioechoes").put("v", 1)
        val fav = JSONArray()
        favorites.forEach { fav.put(episodeJson(it)) }
        root.put("favorites", fav)
        val fs = JSONArray()
        favSeries.forEach { fs.put(it) }
        root.put("favSeries", fs)
        val pl = JSONArray()
        playlists.forEach { p ->
            val eps = JSONArray()
            p.eps.forEach { eps.put(episodeJson(it)) }
            pl.put(JSONObject().put("name", p.name).put("eps", eps))
        }
        root.put("playlists", pl)
        val pd = JSONArray()
        played.forEach { pd.put(it) }
        root.put("played", pd)
        val fst = JSONArray()
        favStations.forEach { fst.put(it) }
        root.put("favStations", fst)
        val bm = JSONArray()
        bookmarks.forEach { bm.put(bookmarkJson(it)) }
        root.put("bookmarks", bm)
        fun strings(key: String, list: List<String>) {
            val a = JSONArray()
            list.forEach { a.put(it) }
            root.put(key, a)
        }
        strings("followedFeeds", followedFeeds)
        strings("customFeeds", customFeeds)
        strings("recentStations", recentStations)
        strings("removedFeeds", removedFeeds)
        return root.toString()
    }

    /** Throws if the text is not a RadioEchoes backup. */
    fun parse(text: String): Data {
        val root = JSONObject(text)
        require(root.optString("app") == "radioechoes" && root.has("v")) { "Not a RadioEchoes backup" }
        fun eps(a: JSONArray?): List<Episode> =
            if (a == null) emptyList() else (0 until a.length()).map { episodeFrom(a.getJSONObject(it)) }
        val fs = root.optJSONArray("favSeries")
        val pd = root.optJSONArray("played")
        val pl = root.optJSONArray("playlists")
        val fst = root.optJSONArray("favStations")
        fun strings(key: String): List<String> {
            val a = root.optJSONArray(key) ?: return emptyList()
            return (0 until a.length()).map { a.getString(it) }
        }
        val bmArr = root.optJSONArray("bookmarks")
        val bms = if (bmArr == null) emptyList() else (0 until bmArr.length()).mapNotNull {
            try { bookmarkFrom(bmArr.getJSONObject(it)) } catch (e: Exception) { null }
        }
        return Data(
            eps(root.optJSONArray("favorites")),
            if (fs == null) emptyList() else (0 until fs.length()).map { fs.getString(it) },
            if (pl == null) emptyList() else (0 until pl.length()).map {
                val o = pl.getJSONObject(it)
                Playlist(o.getString("name"), eps(o.optJSONArray("eps")))
            },
            if (pd == null) emptyList() else (0 until pd.length()).map { pd.getInt(it) },
            if (fst == null) emptyList() else (0 until fst.length()).map { fst.getString(it) },
            bms, strings("followedFeeds"), strings("customFeeds"), strings("recentStations"), strings("removedFeeds")
        )
    }

    fun mergeEpisodes(current: List<Episode>, incoming: List<Episode>): List<Episode> =
        current + incoming.filter { n -> current.none { it.id == n.id } }.distinctBy { it.id }

    fun mergePlaylists(current: List<Playlist>, incoming: List<Playlist>): List<Playlist> {
        val out = current.toMutableList()
        for (p in incoming) {
            val i = out.indexOfFirst { it.name.equals(p.name, ignoreCase = true) }
            if (i < 0) out.add(p) else out[i] = out[i].copy(eps = mergeEpisodes(out[i].eps, p.eps))
        }
        return out
    }
}
