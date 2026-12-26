package com.radioechoes.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun at(t: Long, pattern: String = "EEE d MMM, h:mm a") = SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(t))

/** Theater Channel's line-up on Now Playing, in the phone's own time. */
@Composable
fun TheaterBlock() {
    val slots = remember { TheaterCore.upcoming(System.currentTimeMillis()).take(8) }
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Text("Schedule", style = MaterialTheme.typography.titleSmall)
        slots.forEachIndexed { i, s -> Text((if (i == 0) "Now" else at(s.start, "EEE h:mm a")) + "  " + s.show) }
    }
}

/** What is on now, and a search for when a show is next on. */
@Composable
fun OnNowScreen() {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf(0) }
    val timetables = remember { mutableStateMapOf<String, List<GridCore.Slot>>() }
    LaunchedEffect(Unit) {
        val now = System.currentTimeMillis()
        timetables[TheaterCore.STATION] = TheaterCore.upcoming(now)
        val text = ctx.assets.open("stations.csv").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val grids = LiveParse.parse(text).mapNotNull { s -> GridCore.pageFor(s.url)?.let { s.title to it } }.distinctBy { it.second }
        pending = grids.size
        for ((name, page) in grids) {
            val slots = GridCore.upcoming(gridRows(page), System.currentTimeMillis(), 400)
            if (slots.isNotEmpty()) timetables[name] = slots
            pending--
        }
    }
    val q = query.trim()
    val now = System.currentTimeMillis()
    val lines: List<Pair<String, GridCore.Slot>> =
        if (q.isEmpty()) timetables.mapNotNull { (n, l) -> l.firstOrNull()?.let { n to it } }.sortedBy { it.first }
        else timetables.flatMap { (n, l) -> l.filter { it.show.contains(q, true) && it.start < now + 7 * 86_400_000L }.map { n to it } }
            .sortedBy { it.second.start }.take(60)
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("On now", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(vertical = 12.dp))
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("When is it on? Type a show") })
        Text(if (q.isEmpty()) "On now" else "Next 7 days", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(vertical = 8.dp))
        if (pending > 0) Text("Reading $pending more timetables…")
        else if (lines.isEmpty()) Text("Nothing found.")
        LazyColumn(Modifier.weight(1f)) {
            items(lines.size) { i ->
                val (station, slot) = lines[i]
                Column(Modifier.fillMaxWidth().clickable { Nav.push(Screen.Radio) }.padding(vertical = 8.dp)) {
                    Text(slot.show)
                    Text(if (q.isEmpty()) station else at(slot.start) + " · " + station, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
