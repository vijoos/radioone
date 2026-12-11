package com.radioechoes.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The live radio stations bundled with the app (assets/stations.csv), read once. */
object LiveStations {
    var all by mutableStateOf<List<LiveStation>>(emptyList())
        private set

    fun load(ctx: Context) {
        if (all.isNotEmpty()) return
        try {
            val text = ctx.assets.open("stations.csv").bufferedReader(Charsets.UTF_8).use { it.readText() }
            all = LiveParse.parse(text)
        } catch (e: Exception) {
            // The list stays empty; the screen says so.
        }
    }
}

/** A live station as something the player can play (it has no date, length or resume point). */
fun LiveStation.toEpisode(): Episode =
    Episode(id = id, title = title, series = "Live radio · $place", genre = artGenre, url = url)
