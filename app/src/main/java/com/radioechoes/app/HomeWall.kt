package com.radioechoes.app

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

private val TILE = 112.dp
private const val WALL_SHOWS = 30
private const val WALL_ROWS = 3

/** The top of Home: a greeting for the time of day (with a small seasonal sign), tinted softly to match. */
@Composable
fun HomeHeader() {
    val mood = remember { AtmosphereCore.of(LocalDateTime.now().hour, LocalDate.now()) }
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(mood.tint).copy(alpha = 0.22f), Color.Transparent)))
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    (mood.greeting + " " + mood.badge).trim(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text("RadioEchoes · Old time radio, any time.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { Nav.push(Screen.Settings) }) { Icon(Icons.Filled.Settings, "Settings") }
        }
    }
}

/** Two quick doors under the greeting: Bedtime, and a surprise from the archives. */
@Composable
fun HomeQuickRow(app: Context) {
    var bedtime by remember { mutableStateOf(false) }
    if (bedtime) BedtimeDialog(app) { bedtime = false }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilledTonalButton(onClick = { bedtime = true }) { Text("🌙 Bedtime") }
        FilledTonalButton(onClick = { Channels.tuneMix(app) }) { Text("🎲 Surprise me") }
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

/** Pick how long and what kind, and the app tunes a station and sets the sleep timer. */
@Composable
private fun BedtimeDialog(app: Context, onDone: () -> Unit) {
    var minutes by remember { mutableIntStateOf(60) }
    var mood by remember { mutableStateOf("Mystery") }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Bedtime") },
        text = {
            Column {
                Text("How long should it play?")
                Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30, 60, 90).forEach { m -> PillButton("$m min", minutes == m) { minutes = m } }
                }
                Text("What kind of shows?")
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Comedy", "Mystery", "Drama").forEach { m -> PillButton(m, mood == m) { mood = m } }
                }
                Row(Modifier.padding(top = 6.dp, bottom = 8.dp)) {
                    PillButton("Surprise me", mood == "Surprise") { mood = "Surprise" }
                }
                Text(
                    "The radio pauses by itself when the time is up.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (mood == "Surprise") Channels.tuneMix(app) else Channels.tuneSite(app, mood)
                Playback.setSleep(minutes)
                Toast.makeText(app, "Bedtime: $minutes minutes. Sleep well.", Toast.LENGTH_SHORT).show()
                onDone()
            }) { Text("Start") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } }
    )
}

/** "Next unheard": the main genre you have heard least of, with one button to tune it. */
@Composable
fun HomeNudgeCard(app: Context) {
    val hist = Store.history.toList()
    val nudge = remember(hist.size, SeriesDirectory.loadedTick) {
        val heard = hist.distinctBy { it.id }.groupingBy { Art.genreOf(it) }.eachCount()
        NudgeCore.pick(heard, LocalDate.now().dayOfYear)
    } ?: return
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("NEXT UNHEARD", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(
                    NudgeCore.headline(nudge),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    "Try the ${NudgeCore.label(nudge.genre)} station.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(Modifier.width(12.dp))
            Button(onClick = { Channels.tuneSite(app, nudge.genre) }) { Text("Tune in") }
        }
    }
}

/**
 * The Cover Wall: three rows of show covers drifting past, each row in its own direction and speed.
 * Tap a cover to play an episode of that show; hold it to open the show. Touch a row to stop it drifting.
 */
@Composable
fun CoverWall() {
    val dir by rememberLoad("wall-series") { SeriesDirectory.load() }
    var reshuffles by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current.applicationContext
    val haveCovers = Art.covers.isNotEmpty()

    SectionTitle("On the wall", "Shuffle") { reshuffles++ }
    when (val d = dir) {
        is Load.Loading -> Spinner()
        is Load.Err -> Text(
            "The wall needs the internet to find the shows.",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        is Load.Ok -> {
            val rows = remember(d.v, haveCovers, reshuffles) {
                val all = d.v.map { WallShow(it.name, it.genres.firstOrNull().orEmpty(), Art.coverFor(it.name).isNotBlank()) }
                WallCore.rows(WallCore.choose(all, WallCore.seed(LocalDate.now().toEpochDay(), reshuffles), WALL_SHOWS), WALL_ROWS)
            }
            val speeds = listOf(16f, 24f, 12f)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEachIndexed { i, row ->
                    DriftRow(
                        shows = row,
                        reverse = i % 2 == 1,
                        speedDpPerSec = speeds[i % speeds.size],
                        onTap = { s ->
                            Toast.makeText(ctx, "Finding an episode of ${s.name}…", Toast.LENGTH_SHORT).show()
                            scope.launch {
                                try {
                                    val page = Site.loadPage(Site.seriesUrl(s.name), s.name, false)
                                    if (page.episodes.isEmpty()) {
                                        Toast.makeText(ctx, "No episodes were found for ${s.name}.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Playback.play(page.episodes.shuffled(), 0)
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Toast.makeText(ctx, "The website could not be reached.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onHold = { s -> Nav.push(Screen.SeriesEps(s.name)) }
                    )
                }
            }
            Text(
                "Tap a cover to play · hold it to open the show",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun DriftRow(
    shows: List<WallShow>,
    reverse: Boolean,
    speedDpPerSec: Float,
    onTap: (WallShow) -> Unit,
    onHold: (WallShow) -> Unit
) {
    val n = shows.size
    if (n == 0) return
    // The row repeats the same few shows round and round; it starts far from the left end so it can drift either way.
    val state = rememberLazyListState(initialFirstVisibleItemIndex = n * 1000)
    val touched by state.interactionSource.collectIsDraggedAsState()
    val speedPx = with(LocalDensity.current) { speedDpPerSec.dp.toPx() }
    LaunchedEffect(n, touched) {
        if (touched) return@LaunchedEffect
        var last = 0L
        while (true) {
            val t = withFrameNanos { it }
            if (last != 0L) state.scrollBy((if (reverse) -speedPx else speedPx) * ((t - last) / 1_000_000_000f))
            last = t
        }
    }
    LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(count = n * 2000) { i ->
            val s = shows[i % n]
            WallTile(s, { onTap(s) }, { onHold(s) })
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WallTile(s: WallShow, onTap: () -> Unit, onHold: () -> Unit) {
    Box(
        Modifier
            .size(TILE)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onTap, onLongClick = onHold)
    ) {
        SeriesArt(s.name, s.genre, Modifier.fillMaxSize())
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            Text(
                s.name,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
