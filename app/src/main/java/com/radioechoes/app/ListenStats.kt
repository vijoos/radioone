package com.radioechoes.app

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
        p.edit().putLong(key, p.getLong(key, 0L) + seconds).apply()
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

    fun done(ctx: Context): Int = prefs(ctx).getStringSet("done|" + month(), emptySet()).orEmpty().size
}

@Composable
fun MyListeningRow() {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text("My listening") }
    if (!open) return
    val shows = ListenStats.shows(ctx)
    AlertDialog(
        onDismissRequest = { open = false },
        confirmButton = { TextButton(onClick = { open = false }) { Text("Close") } },
        title = { Text("My listening this month") },
        text = {
            Column {
                Text("Time listened: " + StatsCore.time(shows.values.sum()))
                Text("Episodes finished: " + ListenStats.done(ctx))
                if (shows.isEmpty()) Text("Counting starts now. Play something.")
                else StatsCore.top(shows, 5).forEachIndexed { i, s -> Text("${i + 1}. ${s.first}: ${StatsCore.time(s.second)}") }
            }
        }
    )
}
