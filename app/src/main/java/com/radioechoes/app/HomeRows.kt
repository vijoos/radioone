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
