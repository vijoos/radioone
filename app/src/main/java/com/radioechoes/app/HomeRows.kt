package com.radioechoes.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate

private val TILE = 124.dp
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

/** Row 1, "Today": the shows first broadcast on today's date. */
@Composable
fun HomeTodayRow() {
    val today by rememberLoad("home-today") { Site.loadPage(Site.onThisDayUrl(), null, false) }
    SectionTitle("Today")
    when (val t = today) {
        is Load.Loading -> RowNote("Looking for today's shows…")
        is Load.Err -> RowNote("The website could not be reached just now.")
        is Load.Ok -> {
            val eps = remember(t) { t.v.episodes.take(ROW_MAX) }
            if (eps.isEmpty()) {
                RowNote("Nothing is listed for today's date.")
            } else {
                CoverRow {
                    items(eps.size) { i ->
                        val ep = eps[i]
                        CoverTile(ep.title, { Playback.play(eps, i) }) { m -> EpisodeArt(ep, m) }
                    }
                }
            }
        }
    }
}

/** Row 2, "Live OTR Radio": six live stations (your starred ones first). */
@Composable
fun HomeLiveRow(app: Context) {
    remember {
        LiveStations.load(app)
        RadioTab.init(app)
        0
    }
    val seed = LocalDate.now().toEpochDay()
    val stations = remember(LiveStations.all, Store.favStations.size, RadioTab.lastLiveUrl, seed) {
        LiveRowCore.pick(LiveStations.all, Store.favStations.toList(), RadioTab.lastLiveUrl, seed, ROW_MAX)
    }
    SectionTitle("Live OTR Radio")
    if (stations.isEmpty()) {
        RowNote("Looking for the stations…")
    } else {
        CoverRow {
            items(stations.size) { i ->
                val st = stations[i]
                CoverTile(st.title, { Playback.playLive(st.toEpisode()) }) { m -> EpisodeArt(st.toEpisode(), m) }
            }
        }
    }
}

private val OTR_WORDS = listOf("today", "yesterday", "2 days ago")

/** Row 3, "OTR Cat today": the free daily episodes, with two icons at the end for the other two days. */
@Composable
fun HomeOtrcatRow() {
    var day by rememberSaveable { mutableIntStateOf(0) }
    val res by rememberLoad("otrcat:$day") { OtrcatSite.day(OtrcatSite.TABS[day]) }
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
    }
}

/** Row 4, "Listen to Classic Shows": six series; a tap opens the show. */
@Composable
fun HomeClassicsRow() {
    val dir by rememberLoad("home-classics") { SeriesDirectory.load() }
    SectionTitle("Listen to Classic Shows")
    when (val d = dir) {
        is Load.Loading -> RowNote("Looking for the shows…")
        is Load.Err -> RowNote("The website could not be reached just now.")
        is Load.Ok -> {
            val names = remember(d.v) {
                ClassicsCore.pick(d.v.sortedByDescending { it.count }.map { it.name }, ClassicsCore.DEFAULT_SIX, ROW_MAX)
            }
            CoverRow {
                items(names.size) { i ->
                    val n = names[i]
                    CoverTile(n, { Nav.push(Screen.SeriesEps(n)) }) { m -> SeriesArt(n, SeriesDirectory.genreOf(n).orEmpty(), m) }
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

/** One square cover with the name over a dark strip along its bottom edge. */
@Composable
private fun CoverTile(label: String, onClick: () -> Unit, art: @Composable (Modifier) -> Unit) {
    Box(
        Modifier
            .size(TILE)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        art(Modifier.fillMaxSize())
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            Text(
                label,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** A small icon tile at the end of the OTR Cat row that switches it to another day. */
@Composable
private fun DayTile(label: String, clock: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .width(96.dp)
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
