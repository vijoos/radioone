package com.radioechoes.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.SubcomposeAsyncImage
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
private fun ArchiveMark() {
    Icon(
        painterResource(R.drawable.ic_src_archive), contentDescription = null,
        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp)
    )
}

/** One Internet Archive item found by a search, with its own small picture; tapping it opens the episodes inside. */
@Composable
fun ArchiveItemRow(item: ArchiveItem, band: Int = -1) {
    Row(
        Modifier
            .fillMaxWidth()
            .stripe(band)
            .clickable { Nav.push(Screen.ArchiveItemPage(item.identifier, item.title)) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SubcomposeAsyncImage(
            model = ArchiveParse.thumbUrl(item.identifier),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = coverFilter(),
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)),
            loading = { ArchiveMark() },
            error = { ArchiveMark() }
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            Text(
                "Internet Archive",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
}

/** The top few Archive results, shown above the RadioEchoes results in the "All" search. */
@Composable
fun ArchiveStrip(q: String, onSeeAll: () -> Unit) {
    val first by rememberLoad("ia:$q:1") { ArchiveSite.search(q, 1) }
    SectionTitle("From the Internet Archive", "See all", onSeeAll)
    when (val r = first) {
        is Load.Loading -> Text(
            "Searching the Internet Archive…",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        is Load.Err -> Text(
            "The Internet Archive could not be reached just now.",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        is Load.Ok -> {
            if (r.v.items.isEmpty()) {
                Text(
                    "Nothing found there for “$q”.",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                r.v.items.take(3).forEachIndexed { i, it -> ArchiveItemRow(it, i) }
            }
        }
    }
}

/** Archive search results, 50 at a time, with a "Load 50 more" bar under the list. */
@Composable
fun ArchiveResults(q: String) {
    val first by rememberLoad("ia:$q:1") { ArchiveSite.search(q, 1) }
    var extra by remember(q) { mutableStateOf<List<ArchiveItem>>(emptyList()) }
    var next by remember(q) { mutableStateOf(2) }
    var busy by remember(q) { mutableStateOf(false) }
    var err by remember(q) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LoadView(first) { hits ->
        val all = remember(hits, extra) { (hits.items + extra).distinctBy { it.identifier } }
        if (all.isEmpty()) {
            Center { Text("Nothing found on the Internet Archive for “$q”.", textAlign = TextAlign.Center) }
        } else {
            Column(Modifier.fillMaxSize()) {
                LazyColumn(Modifier.weight(1f)) {
                    itemsIndexed(all, key = { _, it -> it.identifier }) { i, it -> ArchiveItemRow(it, i) }
                }
                if (hits.total > all.size) {
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (err.isNotEmpty()) err else "Showing ${all.size} of ${hits.total}",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Button(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    err = ""
                                    try {
                                        val p = ArchiveSite.search(q, next)
                                        extra = extra + p.items
                                        next += 1
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        err = e.message ?: "Could not load more"
                                    }
                                    busy = false
                                }
                            }) { Text(if (busy) "Loading..." else "Load 50 more") }
                        }
                    }
                }
            }
        }
    }
}

/** A page for a show that is only (or also) on the Internet Archive: a search for its name. */
@Composable
fun ArchiveSearchScreen(q: String) {
    Column(Modifier.fillMaxSize()) {
        Header(q, onBack = { Nav.pop() })
        Text(
            "Found on the Internet Archive",
            modifier = Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ArchiveResults(q)
    }
}

/** The episodes inside one Archive item: tap one to play it, or play them all. */
@Composable
fun ArchiveItemScreen(identifier: String, title: String) {
    val res by rememberLoad("iaitem:$identifier") { ArchiveSite.episodes(identifier, title) }
    Column(Modifier.fillMaxSize()) {
        Header(title, onBack = { Nav.pop() }) { BrowserButton("https://archive.org/details/$identifier") }
        LoadView(res) { eps ->
            if (eps.isEmpty()) {
                Center { Text("No playable audio files were found in this item.", textAlign = TextAlign.Center) }
            } else {
                val list = EpisodeOrder.apply(eps, Store.orderMode)
                LazyColumn(Modifier.fillMaxSize()) {
                    if (eps.size > 1) {
                        item(key = "order") { OrderSwitch() }
                        item(key = "play-all") {
                            Button(
                                onClick = { Playback.play(list, 0) },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            ) { Text("Play all ${list.size}") }
                        }
                    }
                    itemsIndexed(list, key = { _, e -> e.id }) { i, e -> EpisodeRow(e, list, i, showSeries = false) }
                }
            }
        }
    }
}
