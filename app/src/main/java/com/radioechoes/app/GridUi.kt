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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup

private val gridCache = HashMap<String, Pair<Long, List<List<String>>>>()

private suspend fun gridRows(page: String): List<List<String>> {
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

/** Now and next for stations that publish a weekly timetable; times in the phone's own zone. */
@Composable
fun GridBlock(stream: String) {
    val page = GridCore.pageFor(stream) ?: return
    val slots by produceState<List<GridCore.Slot>?>(null, page) {
        val rows = gridRows(page)
        while (true) {
            value = GridCore.upcoming(rows, System.currentTimeMillis(), 5)
            delay(60_000)
        }
    }
    val list = slots
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Text("Schedule (Pumpkin FM)", style = MaterialTheme.typography.titleSmall)
        if (list == null) Text("Loading…")
        else if (list.isEmpty()) Text("Could not read the schedule.")
        else list.forEachIndexed { i, s ->
            val time = if (i == 0) "Now" else SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(s.start))
            Text(time + "  ·  " + s.show, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
