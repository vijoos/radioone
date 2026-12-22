package com.radioechoes.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * Keeps saved recordings from piling up (a daily schedule adds a file every day). The rule is chosen in Settings > Storage
 * and applied when the app starts, when a recording is saved and when the rule is changed. Favourites, anything in a playlist
 * and the episode that is playing are never removed.
 */
object RecTidy {
    var index by mutableIntStateOf(0)
        private set

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("rectidy", Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        index = prefs(ctx).getInt("index", 0).coerceIn(0, TidyCore.LABELS.lastIndex)
    }

    fun choose(ctx: Context, i: Int) {
        index = i.coerceIn(0, TidyCore.LABELS.lastIndex)
        prefs(ctx).edit().putInt("index", index).apply()
        run(ctx)
    }

    /** Removes the recordings the rule no longer keeps; returns how many. Call on the main thread. */
    fun run(ctx: Context): Int {
        if (index == 0) return 0
        val files = Recorder.list(ctx)
        if (files.isEmpty()) return 0
        val protectedIds = HashSet<Int>()
        Store.favorites.forEach { protectedIds.add(it.id) }
        Store.playlists.forEach { p -> p.eps.forEach { protectedIds.add(it.id) } }
        Playback.current?.let { protectedIds.add(it.id) }
        val items = files.map { TidyCore.Item(it.name, it.lastModified(), Recorder.episodeOf(it).id in protectedIds) }
        val names = TidyCore.toDelete(items, index, System.currentTimeMillis()).toSet()
        var n = 0
        files.filter { it.name in names }.forEach {
            Recorder.delete(it)
            n++
        }
        return n
    }
}
