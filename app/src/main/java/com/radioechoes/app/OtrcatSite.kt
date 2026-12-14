package com.radioechoes.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** OTRCAT.com's free daily episodes (five a day for today, yesterday and two days ago). */
object OtrcatSite {
    /** The names OTRCAT's own page uses for its three tabs. */
    val TABS = listOf("today", "yesterday", "twodays")
    val LABELS = listOf("Today", "Yesterday", "2 Days Ago")
    private const val KEEP_MS = 3L * 60 * 60 * 1000

    private val cache = HashMap<String, Pair<Long, OtrcatDay>>()

    /** One day's list. Kept for three hours, so the site is asked at most a few times a day. */
    suspend fun day(tab: String): OtrcatDay = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        synchronized(cache) { cache[tab] }?.let { if (now - it.first < KEEP_MS) return@withContext it.second }
        val day = OtrcatParse.parse(Site.rawGet("https://www.otrcat.com/act/daily-downloads/?tab=$tab"))
        if (day.episodes.isNotEmpty()) synchronized(cache) { cache[tab] = now to day }
        day
    }
}
