package com.radioechoes.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Searches the Internet Archive's old time radio collection and lists the episodes inside an item. */
object ArchiveSite {
    private val searches = object : LinkedHashMap<String, ArchiveHits>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ArchiveHits>?): Boolean = size > 12
    }
    private val items = object : LinkedHashMap<String, List<Episode>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Episode>>?): Boolean = size > 20
    }

    /** One page of search results (50 items). Recent answers are kept in memory so the same search is not repeated. */
    suspend fun search(q: String, page: Int): ArchiveHits = withContext(Dispatchers.IO) {
        val url = ArchiveParse.searchUrl(q, page) ?: return@withContext ArchiveHits(emptyList(), 0)
        synchronized(searches) { searches[url] }?.let { return@withContext it }
        val hits = ArchiveParse.parseSearch(Site.rawGet(url))
        synchronized(searches) { searches[url] = hits }
        hits
    }

    /** The playable episodes inside one item (one metadata request, then kept in memory). */
    suspend fun episodes(identifier: String, title: String): List<Episode> = withContext(Dispatchers.IO) {
        synchronized(items) { items[identifier] }?.let { return@withContext it }
        val eps = ArchiveParse.parseItem(Site.rawGet("https://archive.org/metadata/$identifier"), identifier, title, title)
        synchronized(items) { items[identifier] = eps }
        eps
    }
}

/** The monthly list of shows found in the Archive collection (assets/series_index.json); empty if it was not built. */
object ArchiveIndex {
    var shows by mutableStateOf<List<ArchiveShow>>(emptyList())
        private set

    fun load(ctx: Context) {
        if (shows.isNotEmpty()) return
        try {
            val text = ctx.assets.open("series_index.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            shows = ArchiveParse.parseIndex(text)
        } catch (e: Exception) {
            // No index: the Series list simply shows the RadioEchoes series only.
        }
    }
}
