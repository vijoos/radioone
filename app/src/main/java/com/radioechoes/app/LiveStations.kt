package com.radioechoes.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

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
            // Results saved by the old "Check stations" button are forgotten once, so the list is the one he checked by hand.
            val sp = prefs()
            if (sp != null && sp.getInt("health_v", 0) < 3) sp.edit().remove("health").putInt("health_v", 3).apply()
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
        all = LiveParse.withFavourites(LiveParse.withHealth(base, health), Store.favStations.toList())
    }

    /** Re-applies the order after a station was starred or un-starred (favourites first). */
    fun reorder() {
        if (base.isNotEmpty()) refresh()
    }

    /** A station that was tuned in successfully is moved back among the working ones. */
    fun markResponding(url: String) {
        val s = all.firstOrNull { it.url == url } ?: return
        if (s.standby) {
            health = health + (url to true)
            saveHealth()
            refresh()
        }
    }

    fun online(): Boolean {
        val cm = appCtx?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

/** A live station as something the player can play (it has no date, length or resume point). */
fun LiveStation.toEpisode(): Episode =
    Episode(id = id, title = title, series = "Live radio · $place", genre = artGenre, url = url)
