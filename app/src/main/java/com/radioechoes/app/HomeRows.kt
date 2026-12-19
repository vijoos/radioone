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

/** Above the rows: Surprise me, and (when something is half-heard) a button that carries on with it. */
@Composable
fun HomeQuickRow(app: Context) {
    val scope = rememberCoroutineScope()
    val cont = remember(Store.resumeTick, Store.history.size, Store.history.firstOrNull()?.id) {
        Store.history.filter { Store.position(it.id) > 30_000 }.take(12)
    }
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
        if (cont.isNotEmpty()) {
            FilledTonalButton(onClick = { Playback.play(cont, 0) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(cont[0].title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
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

/** Row 1, "This Day That Year": the shows first broadcast on today's date in past years, as plain text cards. */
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
                CoverRow {
                    items(eps.size) { i ->
                        val ep = eps[i]
                        val year = Regex("^\\d{4}").find(ep.date)?.value.orEmpty()
                        TextCard(ep.series.ifBlank { ep.title }, if (ep.series.isBlank()) "" else ep.title, year) { Playback.play(eps, i) }
                    }
                    item(key = "more") { MoreTile { Nav.push(Screen.OnThisDay) } }
                }
            }
        }
    }
}

/** Row 2, "Live OTR Radio": six live stations, the ones you played most recently first. */
@Composable
fun HomeLiveRow(app: Context) {
    remember {
        LiveStations.load(app)
        RadioTab.init(app)
        0
    }
    val seed = LocalDate.now().toEpochDay()
    val stations = remember(LiveStations.all, Store.recentStations.toList(), Store.favStations.size, RadioTab.lastLiveUrl, seed) {
        LiveRowCore.pick(LiveStations.all, Store.recentStations.toList(), RadioTab.lastLiveUrl, Store.favStations.toList(), seed, ROW_MAX)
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
            item(key = "more") {
                MoreTile {
                    RadioTab.choose(app, true)
                    Nav.tab(Screen.Radio)
                }
            }
        }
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

/** The week's candidate classic shows, shared by the classics row (which loads them) and the show of the day card. */
object ClassicsPoolState {
    var pool by mutableStateOf<List<ClassicPick>>(emptyList())
}

/** A card under the buttons: one show picked for today. Nothing is drawn until the candidate shows are known. */
@Composable
fun HomeShowOfDay() {
    val seed = LocalDate.now().toEpochDay()
    val pool = ClassicsPoolState.pool
    val pick = remember(pool, seed) {
        ClassicsCore.showOfTheDay(pool, ClassicsCore.pickDaily(pool, seed), seed)
    } ?: return
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { Nav.push(Screen.SeriesEps(pick.name)) }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Show of the day · " + ClassicsCore.label(pick.genre),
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

/**
 * Row 4, "Listen to Classic Shows": one show from each of six genres, a different one each day; a tap opens the show.
 * The candidate shows are worked out once a week and kept; the day's six are chosen from them on the phone.
 */
@Composable
fun HomeClassicsRow() {
    val ctx = LocalContext.current.applicationContext
    val prefs = remember { ctx.getSharedPreferences("home", Context.MODE_PRIVATE) }
    var saved by remember { mutableStateOf(ClassicsCache.decode(prefs.getString("classicsPool", "").orEmpty())) }
    val have = saved
    val stale = have == null || ClassicsCache.isStale(have.first, System.currentTimeMillis())
    LaunchedEffect(have) { ClassicsPoolState.pool = have?.second.orEmpty() }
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
    SectionTitle("Listen to Classic Shows")
    val seed = LocalDate.now().toEpochDay()
    val picks = remember(saved, seed) { saved?.second?.let { ClassicsCore.pickDaily(it, seed) } }
    if (picks == null || picks.isEmpty()) {
        RowNote("Looking for the shows…")
    } else {
        CoverRow {
            items(picks.size) { i ->
                val p = picks[i]
                CoverTile(p.name, { Nav.push(Screen.SeriesEps(p.name)) }, ClassicsCore.label(p.genre)) { m ->
                    SeriesArt(p.name, p.genre, m)
                }
            }
            item(key = "more") {
                MoreTile {
                    Nav.browseTab = 1
                    Nav.tab(Screen.Browse)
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

/** One square cover with the name (and, if given, a small line under it) over a dark strip along its bottom edge. */
@Composable
private fun CoverTile(label: String, onClick: () -> Unit, sub: String? = null, art: @Composable (Modifier) -> Unit) {
    Box(
        Modifier
            .size(TILE)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        art(Modifier.fillMaxSize())
        Column(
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
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (sub != null) {
                Text(
                    sub,
                    color = Color(0xFFDDDDDD),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** A card that is only text: the show's name large and bold on top, the episode's name smaller below, the year and a play mark at the foot. */
@Composable
private fun TextCard(series: String, episode: String, year: String, onClick: () -> Unit) {
    Column(
        Modifier
            .width(172.dp)
            .height(TILE)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                series,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (episode.isNotBlank()) {
                Text(
                    episode,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                year,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Filled.PlayArrow, "Play", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        }
    }
}

/** The last card of every row: opens the full list for that row. */
@Composable
private fun MoreTile(onClick: () -> Unit) {
    Column(
        Modifier
            .width(96.dp)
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
