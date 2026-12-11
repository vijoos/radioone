package com.radioechoes.app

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate

/** The seasonal card on Home (Christmas in December, Halloween in October); nothing at other times of the year. */
@Composable
fun HomeSeasonCard() {
    val season = remember { Seasons.on(LocalDate.now()) } ?: return
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(if (season.key == "halloween") R.drawable.ic_horror else R.drawable.ic_star),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    season.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    season.tagline,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Button(onClick = { Nav.push(Screen.Season(season.key)) }) { Text("Open") }
        }
    }
}

/** A seasonal page: the live stations that fit, then a shuffled mix of episodes found on RadioEchoes. */
@Composable
fun SeasonScreen(key: String) {
    val ctx = LocalContext.current.applicationContext
    remember {
        LiveStations.load(ctx)
        0
    }
    val season = Seasons.byKey(key) ?: Seasons.christmas
    val res by rememberLoad("season:" + season.key) { Site.loadPage(Site.searchPageUrl(season.search, 1), null, false) }
    val stations = remember(LiveStations.all, season) { Seasons.stationsFor(season, LiveStations.all) }
    val eps = remember(res) {
        val r = res
        if (r is Load.Ok) r.v.episodes.shuffled() else emptyList()
    }
    Column(Modifier.fillMaxSize()) {
        Header(season.title, onBack = { Nav.pop() })
        LazyColumn(Modifier.fillMaxSize()) {
            item(key = "intro") {
                Text(
                    season.tagline,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (stations.isNotEmpty()) {
                item(key = "st-title") { SectionTitle("Live stations") }
                items(stations, key = { "st" + it.id }) { s -> LiveStationRow(s) }
            }
            item(key = "ep-title") { SectionTitle("Episodes from RadioEchoes") }
            when (val r = res) {
                is Load.Loading -> item(key = "ep-load") { Spinner() }
                is Load.Err -> item(key = "ep-err") { ErrorBox(r.msg) }
                is Load.Ok -> {
                    if (eps.isEmpty()) {
                        item(key = "ep-none") {
                            Text(
                                "No episodes were found just now.",
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        item(key = "ep-mix") {
                            Button(
                                onClick = { Playback.play(eps, 0) },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            ) { Text("Play a shuffled mix") }
                        }
                        itemsIndexed(eps, key = { _, e -> "ep" + e.id }) { i, e -> EpisodeRow(e, eps, i) }
                    }
                }
            }
            item(key = "bottom") { Spacer(Modifier.padding(8.dp)) }
        }
    }
}
