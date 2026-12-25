package com.radioechoes.app

import android.content.Context
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Listening time per show and finished episodes, kept per month on this phone only. */
object ListenStats {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("stats", Context.MODE_PRIVATE)
    private fun month() = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun add(ctx: Context, show: String, seconds: Long) {
        val key = "s|" + month() + "|" + show
        val p = prefs(ctx)
        p.edit().putLong(key, p.getLong(key, 0L) + seconds)
            .putLong("t|" + month() + "|" + show, System.currentTimeMillis()).apply()
    }

    fun finished(ctx: Context, id: Int) {
        val key = "done|" + month()
        val p = prefs(ctx)
        val set = p.getStringSet(key, emptySet()).orEmpty()
        if (id.toString() !in set) p.edit().putStringSet(key, set + id.toString()).apply()
    }

    fun shows(ctx: Context): Map<String, Long> {
        val start = "s|" + month() + "|"
        return prefs(ctx).all.filterKeys { it.startsWith(start) }
            .map { it.key.removePrefix(start) to (it.value as? Long ?: 0L) }.toMap()
    }

    fun lastAt(ctx: Context, show: String): Long = prefs(ctx).getLong("t|" + month() + "|" + show, 0L)

    fun done(ctx: Context): Int = prefs(ctx).getStringSet("done|" + month(), emptySet()).orEmpty().size
}

/** The month's listening, on the Settings page: the show heard most recently comes first. */
@Composable
fun ListeningSection() {
    val ctx = LocalContext.current
    val shows = ListenStats.shows(ctx)
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        TextButton(onClick = { open = !open }) { Text(if (open) "Hide listening history" else "Show listening history") }
        if (!open) return@Column
        Text("This month: " + StatsCore.time(shows.values.sum()) + ", episodes finished: " + ListenStats.done(ctx))
        if (shows.isEmpty()) Text("Nothing counted yet.")
        else StatsCore.recent(shows, { ListenStats.lastAt(ctx, it) }, 15).forEach { Text("${it.first}: ${StatsCore.time(it.second)}") }
    }
}
