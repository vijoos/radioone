package com.radioechoes.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup

private val gridCache = HashMap<String, Pair<Long, List<List<String>>>>()

internal suspend fun gridRows(page: String): List<List<String>> {
    gridCache[page]?.let { if (System.currentTimeMillis() - it.first < 12 * 3600_000L) return it.second }
    val rows = withContext(Dispatchers.IO) {
        try {
            Jsoup.connect(page).userAgent("RadioOne (personal app)").timeout(15000).get()
                .select("table tr").map { tr -> tr.select("th, td").map { it.text() } }
        } catch (e: Exception) { emptyList<List<String>>() }
    }
    if (rows.isNotEmpty()) gridCache[page] = System.currentTimeMillis() to rows
    return rows
}

/** A station's weekly timetable with Notify and Record on each programme; times in the phone's own zone. */
@Composable
fun GridBlock(stream: String, station: String) {
    val zone = AirTime.zone(androidx.compose.ui.platform.LocalContext.current)
    val page = GridCore.pageFor(stream) ?: return
    val ctx = LocalContext.current.applicationContext
    var all by remember(page) { mutableStateOf(false) }
    var changed by remember { mutableStateOf(0) }
    val slots by produceState<List<GridCore.Slot>?>(null, page) {
        val rows = gridRows(page)
        while (true) {
            value = GridCore.upcoming(rows, System.currentTimeMillis(), 400)
            delay(60_000)
        }
    }
    fun say(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_LONG).show()
    val list = slots
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Text("Schedule (Pumpkin FM)", style = MaterialTheme.typography.titleSmall)
        if (list == null) Text("Loading…")
        else if (list.isEmpty()) Text("Could not read the schedule.")
        else {
            var day = ""
            val weekEnd = System.currentTimeMillis() + 7 * 86_400_000L
            val shown = list.filter { it.start < weekEnd }.let { if (all) it else it.take(6) }
            shown.forEachIndexed { i, s ->
                val d = SimpleDateFormat("EEEE d MMMM", Locale.ENGLISH).apply { timeZone = zone }.format(Date(s.start))
                if (d != day) {
                    day = d
                    Text(d, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                }
                val time = if (i == 0) "Now" else SimpleDateFormat("h:mm a", Locale.ENGLISH).apply { timeZone = zone }.format(Date(s.start))
                val end = list.getOrNull(i + 1)?.start ?: (s.start + 3_600_000L)
                val reminded = changed >= 0 && GridReminders.has(ctx, s.start, station, s.show)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(time + "  " + s.show, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    if (i > 0) TextButton(onClick = {
                        GridReminders.toggle(ctx, s.start, station, s.show)
                        changed++
                    }) { Text(if (reminded) "Notifying" else "Notify") }
                    TextButton(onClick = {
                        val plan = RecordPlan.forRow(s.start, end, System.currentTimeMillis())
                        say(RecSchedules.addOnce(s.show, stream, plan) ?: "Recording scheduled: " + s.show)
                    }) { Text("Record") }
                }
            }
            TextButton(onClick = { all = !all }) { Text(if (all) "Show less" else "Show the whole week") }
        }
    }
}
