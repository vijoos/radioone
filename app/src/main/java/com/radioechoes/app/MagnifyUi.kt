package com.radioechoes.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The magnifier: each query on the Internet Archive, then on RadioEchoes, stopping at the first with results. */
@Composable
fun MagnifyScreen(queries: List<String>) {
    var at by remember(queries) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Header("Search", onBack = { Nav.pop() })
        if (at >= queries.size * 2) {
            Center { Text("Nothing found for this show.") }
        } else {
            val q = queries[at / 2]
            val archive = at % 2 == 0
            Text(
                "“$q” on " + (if (archive) "the Internet Archive" else "RadioEchoes"),
                Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodySmall
            )
            Box(Modifier.weight(1f)) {
                key(at) { if (archive) ArchiveStep(q) { at++ } else SiteStep(q) { at++ } }
            }
        }
    }
}

@Composable
private fun ArchiveStep(q: String, next: () -> Unit) {
    val result by rememberLoad("magnify-ia:$q") { ArchiveSite.search(q, 1) }
    when (val r = result) {
        is Load.Loading -> Center { Text("Searching…") }
        is Load.Ok -> if (r.v.items.isEmpty()) LaunchedEffect(Unit) { next() } else ArchiveResults(q)
        is Load.Err -> LaunchedEffect(Unit) { next() }
    }
}

@Composable
private fun SiteStep(q: String, next: () -> Unit) {
    val result by rememberLoad("magnify-re:$q") { Site.loadPage(Site.searchPageUrl(q, 1), null, false) }
    when (val r = result) {
        is Load.Loading -> Center { Text("Searching…") }
        is Load.Ok -> if (r.v.episodes.isEmpty()) LaunchedEffect(Unit) { next() } else SearchResults(q, r.v)
        is Load.Err -> LaunchedEffect(Unit) { next() }
    }
}
