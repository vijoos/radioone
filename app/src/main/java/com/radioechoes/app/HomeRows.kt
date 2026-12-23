package com.radioechoes.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import java.time.LocalDate

private val TILE = 104.dp
private const val ROW_MAX = 6

/** The top of Home: the app's name and the way into Settings. */
@Composable
fun HomeTitle() {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Radio One",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = { Nav.push(Screen.Settings) }) { Icon(Icons.Filled.Settings, "Settings") }
    }
}

/** Above the rows: Surprise me, and (when something is half-heard) a button that carries on with it. */
@Composable
fun HomeQuickRow(app: Context) {
    val scope = rememberCoroutineScope()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledTonalButton(onClick = { scope.launch { Channels.ensureCatalog(app); Channels.tuneMix(app) } }) {
            Icon(Icons.Filled.Shuffle, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Surprise me")
        }
    }
    Channels.status?.let {
        Text(
            it,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

/** "This Day That Year": the shows first broadcast on today's date in past years, as covers with the date as day/month/year. */
@Composable
fun HomeTodayRow() {
    val today by rememberCachedLoad("home-today") { Site.loadPage(Site.onThisDayUrl(), null, false) }
    SectionTitle("This Day That Year")
    when (val t = today) {
        is Load.Loading -> RowNote("Looking for today's shows…")
        is Load.Err -> RowNote("The website could not be reached just now.")
        is Load.Ok -> {
            val eps = remember(t) { t.v.episodes.take(ROW_MAX) }
            if (eps.isEmpty()) {
                RowNote("Nothing is listed for today's date.")
            } else {
                val today = remember { LocalDate.now() }
                CoverRow {
                    items(eps.size) { i ->
                        val ep = eps[i]
                        CoverTile(
                            ep.series.ifBlank { ep.title },
                            { Playback.play(eps, i) },
                            fmtThisDay(ep.date, today.dayOfMonth, today.monthValue).ifBlank { null }
                        ) { m -> EpisodeArt(ep, m) }
                    }
                    item(key = "more") { MoreTile { Nav.push(Screen.OnThisDay) } }
                }
            }
        }
    }
}

/**
 * A card under the buttons: one show picked for today, with its cover. The candidate shows are worked out once a week
 * from the show directory and kept; the day's pick is made on the phone. Nothing is drawn until they are known.
 */
@Composable
fun HomeShowOfDay() {
    val ctx = LocalContext.current.applicationContext
    val prefs = remember { ctx.getSharedPreferences("home", Context.MODE_PRIVATE) }
    var saved by remember { mutableStateOf(ClassicsCache.decode(prefs.getString("classicsPool", "").orEmpty())) }
    val have = saved
    val stale = have == null || ClassicsCache.isStale(have.first, System.currentTimeMillis())
    LaunchedEffect(stale) {
        if (!stale) return@LaunchedEffect
        delay(3000) // let the page appear first; this reads the whole show directory
        val dir = try {
            SeriesDirectory.load()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        if (dir != null) {
            val pool = ClassicsCore.candidatePool(dir.map { ClassicInfo(it.name, it.genres.map { g -> Art.key(g) }.distinct(), it.count) })
            if (pool.isNotEmpty()) {
                val now = System.currentTimeMillis()
                prefs.edit().putString("classicsPool", ClassicsCache.encode(pool, now)).apply()
                saved = now to pool
            }
        }
    }
    val seed = LocalDate.now().toEpochDay()
    val pool = have?.second.orEmpty()
    val pick = remember(pool, seed) { ClassicsCore.showOfTheDay(pool, emptyList(), seed) } ?: return
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { Nav.push(Screen.SeriesEps(pick.name)) }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SeriesArt(pick.name, pick.genre, Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Show of the day",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Text(
                pick.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(Icons.Filled.PlayArrow, null, tint = MaterialTheme.colorScheme.primary)
    }
}

private val OTR_WORDS = listOf("today", "yesterday", "2 days ago")

/** Row 3, "OTR Cat today": the free daily episodes, with icons at the end for the other two days and View more. */
@Composable
fun HomeOtrcatRow() {
    var day by rememberSaveable { mutableIntStateOf(0) }
    val res by rememberCachedLoad("otrcat:$day") { OtrcatSite.day(OtrcatSite.TABS[day]) }
    SectionTitle("OTR Cat " + OTR_WORDS[day])
    val eps = when (val r = res) {
        is Load.Ok -> remember(r) { r.v.episodes.map { it.asEpisode() }.take(ROW_MAX) }
        else -> emptyList()
    }
    when (val r = res) {
        is Load.Loading -> RowNote("Looking for the episodes…")
        is Load.Err -> RowNote("OTRCAT could not be reached just now.")
        is Load.Ok -> if (eps.isEmpty()) RowNote("No episodes were listed for this day.")
    }
    CoverRow {
        items(eps.size) { i ->
            val ep = eps[i]
            CoverTile(ep.title, { Playback.play(eps, i) }) { m -> EpisodeArt(ep, m) }
        }
        val others = (0..2).filter { it != day }
        items(others.size) { k ->
            val d = others[k]
            DayTile(OtrcatSite.LABELS[d], d == 1) { day = d }
        }
        item(key = "more") {
            MoreTile {
                Nav.browseTab = 2
                Nav.tab(Screen.Browse)
            }
        }
    }
}

/** "When Radio Was" on Home: the newest days as covers (each day is one file with two shows), then the full list. */
@Composable
fun HomeWrw() {
    val res by rememberCachedLoad("wrw") { wrwRecent().ifEmpty { throw java.io.IOException("none") } }
    SectionTitle(WrwCore.SERIES, "See all") { Nav.push(Screen.Wrw) }
    when (val r = res) {
        is Load.Loading -> RowNote("Looking for recent shows…")
        is Load.Err -> RowNote("Radio Spirits could not be reached just now.")
        is Load.Ok -> CoverRow {
            val eps = r.v.take(ROW_MAX)
            items(eps.size) { i ->
                val ep = eps[i]
                CoverTile(ep.title, { Playback.play(eps, i) }, sub = ep.size) { m -> EpisodeArt(ep, m) }
            }
            item(key = "more") { MoreTile { Nav.push(Screen.Wrw) } }
        }
    }
}

/** The recording running now and the next few scheduled ones; nothing when there are none. */
@Composable
fun HomeRecordings() {
    val now = System.currentTimeMillis()
    val next = RecSchedules.list.mapNotNull { s -> ScheduleCore.nextStart(s, now)?.let { it to s.title } }.sortedBy { it.first }.take(4)
    if (!Recorder.active && next.isEmpty()) return
    val open = {
        Nav.libraryTab = 4
        Nav.tab(Screen.Library)
    }
    val format = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", java.util.Locale.ENGLISH)
    Column {
        SectionTitle("Recordings", "See all") { open() }
        if (Recorder.active) RowNote("● Recording now: " + Recorder.title)
        next.forEach { (at, title) ->
            val time = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).format(format)
            RowNote(time + " · " + title)
        }
    }
}

private const val RECENT_MAX = 8

/** "Recently played" on Home: the last things played (episodes, OTR Cat, live radio), one under the other, each with its cover. */
@Composable
fun HomeRecentList() {
    val list = Store.history.take(RECENT_MAX)
    if (list.isEmpty()) return
    SectionTitle("Recently played", "See all") {
        Nav.libraryTab = 3
        Nav.tab(Screen.Library)
    }
    list.forEachIndexed { i, ep ->
        Row(
            Modifier
                .fillMaxWidth()
                .stripe(i)
                .clickable { Playback.play(list, i) }
                .padding(horizontal = 16.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EpisodeArt(ep, Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(ep.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val sub = ep.subtitle()
                if (sub.isNotBlank()) {
                    Text(
                        sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun RowNote(text: String) {
    Text(
        text,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun CoverRow(content: LazyListScope.() -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

/** One square cover with its name (and, if given, a small line such as the date) below it. */
@Composable
private fun CoverTile(label: String, onClick: () -> Unit, sub: String? = null, art: @Composable (Modifier) -> Unit) {
    Column(
        Modifier
            .width(TILE)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        art(Modifier.size(TILE).clip(RoundedCornerShape(12.dp)))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (sub != null) {
            Text(
                sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** The last card of every row: opens the full list for that row. */
@Composable
private fun MoreTile(onClick: () -> Unit) {
    Column(
        Modifier
            .width(TILE)
            .height(TILE)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(34.dp)
        )
        Text(
            "View more",
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/** A small icon tile at the end of the OTR Cat row that switches it to another day. */
@Composable
private fun DayTile(label: String, clock: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .width(TILE)
            .height(TILE)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painterResource(if (clock) R.drawable.ic_clock else R.drawable.ic_calendar),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(34.dp)
        )
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}
