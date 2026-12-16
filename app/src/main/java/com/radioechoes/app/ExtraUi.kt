package com.radioechoes.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ------------------------------------------------------------------ Home

@Composable
fun HomeScreen() {
    val app = LocalContext.current.applicationContext
    LaunchedEffect(Unit) { Channels.ensureLoaded(app) }
    val tick = Store.resumeTick
    val cont = remember(tick, Store.history.size, Store.history.firstOrNull()?.id) {
        Store.history.filter { Store.position(it.id) > 30_000 }.take(12)
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "title") {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("RadioEchoes", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                    Text("Old time radio, any time.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { Nav.push(Screen.Settings) }) { Icon(Icons.Filled.Settings, "Settings") }
            }
        }
        item(key = "dial") { HomeDial(app) }
        item(key = "season") { HomeSeasonCard() }

        if (cont.isNotEmpty()) {
            item(key = "c-title") { SectionTitle("Continue listening", "Clear all") { Store.clearAllResume() } }
            item(key = "c-row") {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(cont, key = { _, e -> "c" + e.id }) { i, e ->
                        EpisodeBox(e, cont, i, onRemove = { Store.clearResume(e.id) })
                    }
                }
            }
        }
        item(key = "bottom") { Spacer(Modifier.padding(8.dp)) }
    }
}

/** Browse > Today: the free daily episodes from OTRCAT and the shows first broadcast on today's date. */
@Composable
fun TodayTab() {
    val today by rememberLoad("home-today") { Site.loadPage(Site.onThisDayUrl(), null, false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "free") { HomeFreeSection() }
        item(key = "t-title") { SectionTitle("On this day in radio", "See all") { Nav.push(Screen.OnThisDay) } }
        when (val t = today) {
            is Load.Loading -> item(key = "t-load") { Spinner() }
            is Load.Err -> item(key = "t-err") { ErrorBox(t.msg) }
            is Load.Ok -> {
                val eps = t.v.episodes.take(6)
                if (eps.isEmpty()) {
                    item(key = "t-none") {
                        Text(
                            "Nothing is listed for today's date.",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                itemsIndexed(eps, key = { _, ep -> "t" + ep.id }) { i, ep -> OnThisDayRow(ep, eps, i) }
            }
        }
        item(key = "bottom") { Spacer(Modifier.padding(8.dp)) }
    }
}

/** The front door: your last channel with one button to tune in. */
@Composable
fun HomeRadioCard(app: Context) {
    val st = Channels.current
    val playing = Playback.channelMode && Playback.isPlaying
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(iconRes(app, st?.icon ?: "radio")), contentDescription = null,
                tint = st?.color ?: MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("ON YOUR RADIO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(st?.name ?: "Channels", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(if (playing) "Playing now" else "Plays from the start of each show", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Button(onClick = { Channels.play(app) }, enabled = st != null) {
                Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, null)
                Spacer(Modifier.width(4.dp))
                Text(if (playing) "Pause" else "Tune in")
            }
        }
    }
}

/** A short row of sample covers in the chosen picture style (shown under the choice in Settings). */
@Composable
fun GenreStylePreview() {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf("Detective", "SciFi", "Western", "Comedy", "Drama").forEach { g ->
            GenreArt(g, Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(10.dp)))
        }
    }
}

/** OTRCAT.com's free daily episodes: today, yesterday and two days ago, five each, with a tap to play. */
@Composable
fun HomeFreeSection() {
    val uri = LocalUriHandler.current
    var tab by rememberSaveable { mutableStateOf(0) }
    val res by rememberLoad("otrcat:$tab") { OtrcatSite.day(OtrcatSite.TABS[tab]) }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        SectionTitle("Free daily episodes", "OTRCAT.com") { uri.openUri("https://www.otrcat.com/#downloads") }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OtrcatSite.LABELS.forEachIndexed { i, label -> PillButton(label, tab == i) { tab = i } }
        }
        when (val r = res) {
            is Load.Loading -> Text(
                "Looking for the episodes…",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            is Load.Err -> Text(
                "OTRCAT could not be reached just now.",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            is Load.Ok -> {
                val eps = remember(r) { r.v.episodes.map { it.asEpisode() } }
                if (eps.isEmpty()) {
                    Text(
                        "No episodes were listed for this day.",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    if (r.v.heading.isNotEmpty()) {
                        Text(
                            r.v.heading,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    eps.forEachIndexed { i, ep -> OnThisDayRow(ep, eps, i) }
                }
            }
        }
        Text(
            "Free downloads courtesy of OTRCAT.com",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The last live station with one button to tune in (or a way into the station list if none was played yet). */
@Composable
fun HomeLiveCard(app: Context) {
    remember {
        LiveStations.load(app)
        RadioTab.init(app)
        0
    }
    val st = LiveStations.all.firstOrNull { it.url == RadioTab.lastLiveUrl }
    val playing = st != null && Playback.current?.id == st.id && Playback.isPlaying
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(R.drawable.ic_src_live), contentDescription = null,
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("LIVE RADIO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(
                    st?.title ?: "Live stations",
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    if (st != null) (if (playing) Playback.nowPlaying.ifEmpty { "On air now" } else "Your last station") else "${LiveStations.all.size} stations to choose from",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Button(onClick = {
                if (st != null) {
                    Playback.playLive(st.toEpisode())
                } else {
                    RadioTab.choose(app, true)
                    Nav.tab(Screen.Radio)
                }
            }) {
                if (st != null) {
                    Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, null)
                    Spacer(Modifier.width(4.dp))
                }
                Text(if (st == null) "Browse" else if (playing) "Pause" else "Tune in")
            }
        }
    }
}

/** One of today's "On this day" shows as a rounded row: picture, title, series and date, and a play button. */
@Composable
fun OnThisDayRow(ep: Episode, queue: List<Episode>, index: Int) {
    val playing = Playback.current?.id == ep.id
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { Playback.play(queue, index) }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EpisodeArt(ep, Modifier.size(60.dp).clip(RoundedCornerShape(12.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                ep.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                color = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Text(
                ep.subtitle(), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            if (playing && Playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            if (playing && Playback.isPlaying) "Pause" else "Play",
            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp)
        )
    }
}

/** A square card with the show's artwork, used for Continue listening. */
@Composable
fun EpisodeBox(ep: Episode, queue: List<Episode>, index: Int, onRemove: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.width(156.dp).clip(shape).background(MaterialTheme.colorScheme.surface).clickable { Playback.play(queue, index) }
    ) {
        Box {
            EpisodeArt(ep, Modifier.fillMaxWidth().aspectRatio(1f))
            if (onRemove != null) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(28.dp).clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)).clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Close, "Remove from this list", tint = Color.White, modifier = Modifier.size(16.dp)) }
            }
        }
        Column(Modifier.padding(10.dp)) {
            Text(ep.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(
                ep.subtitle(), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (onRemove != null) {
                val pos = Store.position(ep.id)
                val total = ep.sec() * 1000
                if (total > 0) {
                    Spacer(Modifier.padding(top = 4.dp))
                    LinearProgressIndicator(progress = { (pos.toFloat() / total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                }
                Text("Resume at ${fmt(pos)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

// ------------------------------------------------------------------ Browse

@Composable
fun BrowseScreen() {
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Header("Browse")
        TabRow(selectedTabIndex = tab) {
            listOf("Genres", "Series", "Today", "More").forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
            }
        }
        when (tab) {
            0 -> GenresTab()
            1 -> SeriesTab()
            2 -> TodayTab()
            else -> MoreTab()
        }
    }
}

@Composable
fun GenresTab() {
    val genres by rememberLoad("genres") { Site.loadGenres() }
    var more by remember { mutableStateOf(false) }
    val main = listOf("Comedy", "Drama", "Detective", "Mystery", "Thriller", "SciFi", "Western", "Adventure", "Variety", "Historical")
    LazyColumn(Modifier.fillMaxSize()) {
        when (val g = genres) {
            is Load.Loading -> item(key = "gl") { Spinner() }
            is Load.Err -> item(key = "ge") { ErrorBox(g.msg) }
            is Load.Ok -> {
                val head = main.mapNotNull { k -> g.v.firstOrNull { it.key == k } }
                val rest = g.v.filter { l -> main.none { it == l.key } }
                itemsIndexed(head.chunked(2), key = { _, pair -> "m:" + pair.first().key }) { _, pair -> GenreRow(pair) }
                item(key = "more") {
                    TextButton(onClick = { more = !more }, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(if (more) "Fewer genres" else "More genres (${rest.size})")
                    }
                }
                if (more) itemsIndexed(rest.chunked(2), key = { _, pair -> "r:" + pair.first().key }) { _, pair -> GenreRow(pair) }
            }
        }
    }
}

@Composable
private fun GenreRow(pair: List<LinkItem>) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        pair.forEach { l -> GenreTile(l.key, l.label, Modifier.weight(1f)) { Nav.push(Screen.Genre(l.key)) } }
        if (pair.size == 1) Spacer(Modifier.weight(1f))
    }
}

@Composable
fun GenreTile(name: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    val key = Art.key(name)
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Image(
            painterResource(Art.coverRes(LocalContext.current, key)), contentDescription = name,
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(1f)
        )
        if (label.isNotBlank()) {
            Text(
                label, color = Color.White, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
fun SeriesTab() {
    val dir by rememberLoad("series-dir") { SeriesDirectory.load() }
    var q by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = q, onValueChange = { q = it }, singleLine = true,
            placeholder = { Text("Find a series…") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
        )
        LoadView(dir) { all ->
            val ctx = LocalContext.current.applicationContext
            remember {
                ArchiveIndex.load(ctx)
                0
            }
            val merged = remember(all, ArchiveIndex.shows) { ArchiveParse.mergeSeries(all, ArchiveIndex.shows) { SiteMerge.norm(it) } }
            val shown = remember(merged, q) { if (q.isBlank()) merged else merged.filter { it.name.contains(q, ignoreCase = true) } }
            LazyColumn(Modifier.fillMaxSize()) {
                items(shown, key = { it.name }) { s ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { Nav.push(if (s.onSite) Screen.SeriesEps(s.name) else Screen.ArchiveSearch(s.name)) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SeriesArt(s.name, s.genres.firstOrNull().orEmpty(), Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.name, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOf(s.genres.joinToString(", "), s.availability()).filter { it.isNotBlank() }.joinToString(" · "),
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            if (s.onSite) "%,d".format(s.siteCount) else "${s.archiveItems} items",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                }
            }
        }
    }
}

@Composable
fun MoreTab() {
    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "c") { LinkRow("On this day in radio", "Shows first broadcast on today's date") { Nav.push(Screen.OnThisDay) } }
        item(key = "d") { LinkRow("Collections", "Holidays, history and favorite themes") { Nav.push(Screen.Collections) } }
        item(key = "e") { LinkRow("Recent additions", "The newest episodes") { Nav.push(Screen.Recent) } }
    }
}

// ------------------------------------------------------------------ Settings

@Composable
fun ThemeSection() {
    Column(Modifier.padding(horizontal = 8.dp)) {
        ThemeCore.CHOICES.forEach { mode ->
            val (page, accent) = themeSwatch(mode)
            Row(
                Modifier.fillMaxWidth().clickable { Store.setTheme(mode) }.padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = Store.themeMode == mode, onClick = { Store.setTheme(mode) })
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .background(page),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(accent))
                }
                Spacer(Modifier.width(12.dp))
                Text(ThemeCore.label(mode))
            }
        }
    }
}
