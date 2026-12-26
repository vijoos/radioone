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
import android.content.Context
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup

/** What the station has played lately; tapping a title searches for that episode. */
@Composable
fun RecentBlock(station: String) {
    val prefs = LocalContext.current.getSharedPreferences("playlistlinks", Context.MODE_PRIVATE)
    var own by remember(station) { mutableStateOf(prefs.getString(station, null)) }
    var editing by remember(station) { mutableStateOf(false) }
    var text by remember(station) { mutableStateOf("") }
    val page = own ?: RecentCore.pageFor(station)
    val web = RecentCore.webFor(station)
    val browser = LocalUriHandler.current
    Column(Modifier.fillMaxWidth()) {
        if (web != null) TextButton(onClick = { try { browser.openUri(web.second) } catch (e: Exception) { } }) { Text(web.first) }
        TextButton(onClick = { editing = !editing; text = own ?: "" }) { Text(if (page == null) "Add playlist link" else "Change playlist link") }
        if (editing) {
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Online Radio Box link (empty removes yours)") })
            TextButton(onClick = {
                val link = RecentCore.fromLink(text)
                if (link != null || text.isBlank()) {
                    prefs.edit().putString(station, link).apply()
                    own = link
                    editing = false
                }
            }) { Text("Save") }
            if (text.isNotBlank() && RecentCore.fromLink(text) == null) Text("That is not an Online Radio Box station link.")
        }
    }
    if (page != null) RecentList(station, page)
}

@Composable
private fun RecentList(station: String, page: String) {
    val items by produceState<List<RecentCore.Item>?>(null, page) {
        value = null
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
