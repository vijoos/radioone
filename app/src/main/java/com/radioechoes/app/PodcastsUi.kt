package com.radioechoes.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

/** Radio > Podcasts: search the list, follow shows, see new episodes, and add a feed of your own. */
@Composable
fun PodcastsPanel() {
    LaunchedEffect(Unit) {
        Podcasts.load()
        Podcasts.refreshFollowed()
    }
    val scope = rememberCoroutineScope()
    var q by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) } // 0 all, 1 following, 2 new episodes
    var showHidden by rememberSaveable { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    if (adding) AddFeedDialog { adding = false }

    val following = Store.followedFeeds.size
    val newTotal = Podcasts.totalNew()

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it },
                singleLine = true,
                label = { Text("Find a podcast") },
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { adding = true }) { Text("+ Add") }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PillButton("All", filter == 0) { filter = 0 }
            PillButton("Following ($following)", filter == 1) { filter = 1 }
            PillButton(if (newTotal > 0) "New ($newTotal)" else "New", filter == 2) { filter = 2 }
        }

        if (filter == 2) {
            val list = Podcasts.newEpisodes.toList()
            LazyColumn(Modifier.fillMaxSize()) {
                if (following > 0) {
                    item(key = "check") {
                        TextButton(onClick = { scope.launch { Podcasts.refreshFollowed(force = true) } }, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text("Check for new episodes now")
                        }
                    }
                }
                if (list.isEmpty()) {
                    item(key = "none") {
                        Center {
                            Text(
                                if (following == 0) "Follow a podcast with its star, and its new episodes will appear here."
                                else "No new episodes from the podcasts you follow.",
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                itemsIndexed(list, key = { i, e -> "ne$i:${e.id}" }) { i, e -> EpisodeRow(e, list, i) }
            }
        } else {
            val all = Podcasts.everything()
            val base = if (filter == 1) all.filter { Store.isFollowing(it.url) } else all
            val visible = if (showHidden || filter == 1) base else base.filter { !Podcasts.isHidden(it.url) || Store.isFollowing(it.url) }
            val shown = remember(visible, q) { PodcastCore.search(visible, q) }
            val hidden = if (filter == 0 && !showHidden) Podcasts.hiddenCount() else 0
            LazyColumn(Modifier.fillMaxSize()) {
                if (!Podcasts.ready) {
                    item(key = "loading") { Center { Text("Loading the list…") } }
                } else if (shown.isEmpty()) {
                    item(key = "none") {
                        Center {
                            Text(
                                if (filter == 1 && q.isBlank()) "You are not following any podcast yet. Tap the star on one to follow it."
                                else "No podcast matches.",
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                itemsIndexed(shown, key = { i, p -> "p$i:${p.url}" }) { _, p -> PodRow(p) }
                if (hidden > 0) {
                    item(key = "hidden") {
                        TextButton(onClick = { showHidden = true }, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text("$hidden feeds are hidden because they did not work. Show them")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PodRow(p: PodcastInfo) {
    val followed = Store.isFollowing(p.url)
    val fresh = Podcasts.newCounts[p.url] ?: 0
    Row(
        Modifier.fillMaxWidth().clickable { Nav.push(Screen.Podcast(p.url)) }.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(p.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (p.description.isNotBlank()) {
                Text(
                    p.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (fresh > 0) {
            Text(
                "$fresh new",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
        IconButton(onClick = { Podcasts.toggleFollow(p.url, null) }) {
            Icon(
                if (followed) Icons.Filled.Star else Icons.Filled.StarBorder,
                if (followed) "Following, tap to stop" else "Follow this podcast",
                tint = if (followed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    HorizontalDivider()
}

@Composable
private fun AddFeedDialog(onDone: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var bad by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Add a podcast") },
        text = {
            Column {
                Text("Paste the feed address (RSS link) of the podcast.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; bad = false },
                    singleLine = true,
                    label = { Text("https://…") },
                    isError = bad,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                if (bad) Text("That does not look like a web address.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val u = PodcastCore.cleanUrl(text)
                if (PodcastCore.isWebAddress(u)) {
                    Store.addCustomFeed(u)
                    onDone()
                    Nav.push(Screen.Podcast(u))
                } else {
                    bad = true
                }
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } }
    )
}

/** One podcast: its cover, a Follow star, and its episodes (each plays, downloads and can be kept like any other). */
@Composable
fun PodcastScreen(url: String) {
    LaunchedEffect(Unit) { Podcasts.load() }
    val state by rememberLoad("pod:$url") { Podcasts.fetch(url) }
    Column(Modifier.fillMaxSize()) {
        Header(Podcasts.nameOf(url), onBack = { Nav.pop() }) {
            val followed = Store.isFollowing(url)
            IconButton(onClick = { Podcasts.toggleFollow(url, (state as? Load.Ok)?.v) }) {
                Icon(
                    if (followed) Icons.Filled.Star else Icons.Filled.StarBorder,
                    if (followed) "Following, tap to stop" else "Follow this podcast",
                    tint = if (followed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        when (val s = state) {
            is Load.Loading -> Spinner()
            is Load.Err -> Column {
                ErrorBox(s.msg)
                Text(
                    "If this keeps happening the feed is probably gone. It is left out of the podcast list for a week.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                )
            }
            is Load.Ok -> FeedBody(url, s.v)
        }
    }
}

@Composable
private fun FeedBody(url: String, feed: PodFeed) {
    val eps = remember(feed) { feed.episodes.map { PodcastCore.toEpisode(feed, it) } }
    LaunchedEffect(feed) { Podcasts.opened(url, feed) }
    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "head") {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.Top) {
                if (feed.image.isNotBlank()) {
                    AsyncImage(
                        model = feed.image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = coverFilter(),
                        modifier = Modifier.size(96.dp).clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(Modifier.width(14.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(feed.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (feed.description.isNotBlank()) {
                        Text(
                            feed.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
        if (eps.isEmpty()) item(key = "none") { Center { Text("This feed has no episodes.") } }
        itemsIndexed(eps, key = { i, _ -> "pe$i" }) { i, e -> EpisodeRow(e, eps, i) }
    }
}

/** Search > Podcasts: the podcasts whose name or description matches. */
@Composable
fun PodcastSearchResults(query: String) {
    LaunchedEffect(Unit) { Podcasts.load() }
    val list = PodcastCore.search(Podcasts.everything(), query)
    LazyColumn(Modifier.fillMaxSize()) {
        if (list.isEmpty()) item(key = "none") { Center { Text("No podcast matches.") } }
        itemsIndexed(list, key = { i, p -> "sp$i:${p.url}" }) { _, p -> PodRow(p) }
    }
}

/** Library > Bookmarks: saved moments; a tap plays the episode from that moment. */
@Composable
fun BookmarksTab() {
    val list = Store.bookmarks.toList()
    LazyColumn(Modifier.fillMaxSize()) {
        if (list.isEmpty()) {
            item(key = "none") {
                Center { Text("Tap the bookmark button in the player to save a moment here.", textAlign = TextAlign.Center) }
            }
        }
        itemsIndexed(list, key = { i, b -> "bm$i:${b.ep.id}:${b.posMs}" }) { _, b ->
            Row(
                Modifier.fillMaxWidth().clickable { Playback.play(listOf(b.ep), 0, b.posMs) }.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(b.ep.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        b.ep.series + " · saved at " + BookmarkCore.label(b.posMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { Store.removeBookmark(b) }) { Icon(Icons.Filled.Delete, "Delete this bookmark") }
            }
            HorizontalDivider()
        }
    }
}
