package com.radioechoes.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
    connectTimeout = 10_000
    readTimeout = 10_000
    setRequestProperty("User-Agent", "Mozilla/5.0")
}

private fun page(url: String): String = try {
    val c = open(url)
    try { c.inputStream.bufferedReader(Charsets.ISO_8859_1).readText() } finally { c.disconnect() }
} catch (e: Exception) {
    ""
}

private fun exists(url: String): Boolean = try {
    val c = open(url)
    c.requestMethod = "HEAD"
    try { c.responseCode == 200 } finally { c.disconnect() }
} catch (e: Exception) {
    false
}

private suspend fun recent(): List<Episode> = withContext(Dispatchers.IO) {
    coroutineScope {
        val names = async { WrwCore.parse(page(WrwCore.PAST)) + WrwCore.parse(page(WrwCore.FUTURE)) }
        val today = LocalDate.now(ZoneId.of("America/New_York"))
        val days = (0L..20L).map { today.minusDays(it) }
        val found = days.map { d -> async { if (exists(WrwCore.url(d))) d else null } }.awaitAll().filterNotNull()
        val byDay = names.await()
        found.map { d ->
            val shows = byDay[d.format(DateTimeFormatter.ofPattern("MM-dd"))].orEmpty()
            val label = d.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
            Episode(WrwCore.id(d), if (shows.isEmpty()) WrwCore.SERIES + ", " + label else shows.joinToString(" / "), WrwCore.SERIES, url = WrwCore.url(d), size = label)
        }
    }
}

@Composable
fun HomeWrw() {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clickable { Nav.push(Screen.Wrw) }) {
        Column(Modifier.padding(16.dp)) {
            Text(WrwCore.SERIES, style = MaterialTheme.typography.titleMedium)
            Text("A free show from Radio Spirits each day", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun WrwScreen() {
    var list by remember { mutableStateOf<List<Episode>?>(null) }
    var tries by remember { mutableIntStateOf(0) }
    LaunchedEffect(tries) { list = null; list = recent() }
    Column(Modifier.fillMaxSize()) {
        Header(WrwCore.SERIES, onBack = { Nav.pop() })
        val l = list
        if (l == null) Center { Text("Looking for recent shows…") }
        else if (l.isEmpty()) Center { TextButton(onClick = { tries++ }) { Text("No shows could be reached. Tap to retry.") } }
        else LazyColumn {
            itemsIndexed(l) { i, ep ->
                ListItem(
                    headlineContent = { Text(ep.title) },
                    supportingContent = { Text(if (i == 0) "Newest · " + ep.size else ep.size) },
                    modifier = Modifier.clickable { Playback.play(l, i) }
                )
            }
        }
    }
}
