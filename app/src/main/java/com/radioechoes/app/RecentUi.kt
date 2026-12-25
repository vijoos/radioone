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
import androidx.compose.foundation.clickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup

/** What the station has played lately; tapping a title searches for that episode. */
@Composable
fun RecentBlock(station: String) {
    val page = RecentCore.pageFor(station) ?: return
    val items by produceState<List<RecentCore.Item>?>(null, page) {
        value = withContext(Dispatchers.IO) {
            try {
                val rows = Jsoup.connect(page).userAgent("Mozilla/5.0 (Android) RadioOne").timeout(15000).get()
                    .select("table tr").map { tr -> tr.select("td").map { it.text() } }
                RecentCore.items(rows, 10)
            } catch (e: Exception) { emptyList<RecentCore.Item>() }
        }
    }
    val list = items
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Text("Recently played (Online Radio Box)", style = MaterialTheme.typography.titleSmall)
        if (list == null) Text("Loading…")
        else if (list.isEmpty()) Text("Could not read the list.")
        else list.forEach { item ->
            Text(item.time + "  " + item.title, Modifier.fillMaxWidth().clickable {
                val queries = ShowName.queries(true, "", station, item.title)
                if (queries.isNotEmpty()) {
                    Nav.showPlayer = false
                    Nav.push(Screen.Magnify(queries))
                }
            }.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
