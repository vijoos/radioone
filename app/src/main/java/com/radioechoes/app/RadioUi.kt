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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Remembers which side of the Radio tab was open last: live stations, your own channels, or podcasts. */
object RadioTab {
    /** 0 = live stations, 1 = my channels, 2 = podcasts. */
    var side by mutableIntStateOf(0)

    val live: Boolean get() = side == 0

    /** The address of the live station played last (shown as a card on Home). */
    var lastLiveUrl by mutableStateOf("")
    private var loaded = false

    fun init(ctx: Context) {
        if (loaded) return
        loaded = true
        val sp = ctx.getSharedPreferences("channels", Context.MODE_PRIVATE)
        side = sp.getInt("radio_side", if (sp.getBoolean("radio_live", true)) 0 else 1).coerceIn(0, 2)
        lastLiveUrl = sp.getString("last_live", "").orEmpty()
    }

    fun rememberLive(ctx: Context, url: String) {
        lastLiveUrl = url
        ctx.getSharedPreferences("channels", Context.MODE_PRIVATE).edit().putString("last_live", url).apply()
    }

    fun chooseSide(ctx: Context, s: Int) {
        side = s.coerceIn(0, 2)
        ctx.getSharedPreferences("channels", Context.MODE_PRIVATE).edit().putInt("radio_side", side).apply()
    }

    fun choose(ctx: Context, liveSide: Boolean) = chooseSide(ctx, if (liveSide) 0 else 1)
}

/** The Radio tab: live stations, your own channels (Internet Archive + RadioEchoes), and podcasts. */
@Composable
fun RadioScreen() {
    val ctx = LocalContext.current.applicationContext
    remember {
        RadioTab.init(ctx)
        LiveStations.load(ctx)
        0
    }
    Column(Modifier.fillMaxSize()) {
        RadioToggle()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (RadioTab.side) {
                0 -> LiveStationsList()
                1 -> ChannelsScreen()
                else -> PodcastsPanel()
            }
        }
    }
}

@Composable
private fun RadioToggle() {
    val ctx = LocalContext.current.applicationContext
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp)
    ) {
        PillButton("Live", RadioTab.side == 0, Modifier.weight(1f)) { RadioTab.chooseSide(ctx, 0) }
        PillButton("Auto", RadioTab.side == 1, Modifier.weight(1f)) { RadioTab.chooseSide(ctx, 1) }
        PillButton("Podcasts", RadioTab.side == 2, Modifier.weight(1f)) { RadioTab.chooseSide(ctx, 2) }
    }
}

/** A rounded label that is filled when selected; used for the toggle and the genre filter. */
@Composable
fun PillButton(label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LiveStationsList() {
    val all = LiveStations.all
    var q by rememberKeptString("live-q")
    var tag by rememberKeptString("live-tag")
    val tags = remember(all) { LiveParse.tagCounts(all).filter { it.second >= 3 }.map { it.first } }
    val shown = remember(all, q, tag) {
        val needle = q.trim()
        all.filter { s ->
            (tag.isEmpty() || s.tags.any { it.equals(tag, true) }) &&
                (needle.isEmpty() || s.title.contains(needle, true) || s.place.contains(needle, true))
        }
    }

    if (all.isEmpty()) {
        Center { Text("The station list could not be read.", textAlign = TextAlign.Center) }
        return
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = q,
            onValueChange = { q = it },
            singleLine = true,
            label = { Text("Search ${all.size} stations") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item(key = "all") { PillButton("All", tag.isEmpty()) { tag = "" } }
            items(tags, key = { it }) { t -> PillButton(t, tag.equals(t, true)) { tag = if (tag.equals(t, true)) "" else t } }
        }
        Text(
            if (shown.size == all.size) "${all.size} live stations, ${all.count { it.standby }} on standby" else "${shown.size} of ${all.size} stations",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )
        ScanBar()
        if (shown.isEmpty()) {
            Center { Text("No station matches.", textAlign = TextAlign.Center) }
        } else {
            LazyColumn(Modifier.fillMaxSize(), state = rememberKeptListState("live-list")) {
                items(shown, key = { it.id }) { s -> LiveStationRow(s) }
            }
        }
    }
}

/** The "Scan the dial" button above the station list; while scanning it becomes a Stop button. */
@Composable
private fun ScanBar() {
    val scanning = Playback.scanning
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledTonalButton(
            onClick = { if (scanning) Playback.stopScan() else Playback.startScan() },
            shape = RoundedCornerShape(50)
        ) {
            Icon(if (scanning) Icons.Filled.Pause else Icons.Filled.PlayArrow, null)
            Spacer(Modifier.width(6.dp))
            Text(if (scanning) "Stop scanning" else "Scan the dial")
        }
        if (scanning) {
            Spacer(Modifier.width(12.dp))
            Text(
                "Tap a station to stay on it",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** One live station as a list row (used in the Radio tab and on the seasonal pages). */
@Composable
fun LiveStationRow(s: LiveStation) {
    val ctx = LocalContext.current.applicationContext
    val on = Playback.current?.id == s.id
    val said = if (on && Playback.isPlaying) Playback.nowPlaying else ""
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (s.standby && !on) 0.45f else 1f)
            .clickable {
                RadioTab.rememberLive(ctx, s.url)
                Playback.playLive(s.toEpisode())
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GenreArt(s.artGenre, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                s.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.SemiBold,
                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Text(
                when {
                    said.isNotEmpty() -> "♪ $said"
                    s.standby -> "On standby: not responding when last checked"
                    else -> (listOf(s.place) + s.tags.take(2)).joinToString(" · ")
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = if (said.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (on) {
            Icon(
                if (Playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                if (Playback.isPlaying) "Playing, tap to pause" else "Paused, tap to play",
                tint = MaterialTheme.colorScheme.primary
            )
        }
        val starred = Store.isFavStation(s.url)
        IconButton(onClick = { Store.toggleFavStation(s.url) }, modifier = Modifier.size(40.dp)) {
            Icon(
                if (starred) Icons.Filled.Star else Icons.Filled.StarBorder,
                if (starred) "Favourite station, tap to remove" else "Add to favourite stations",
                tint = if (starred) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
}

/** The small icon (with a short name) that shows where the audio now playing comes from. */
@Composable
fun SourceBadge(src: AudioSource) {
    if (src == AudioSource.NONE) return
    val res = when (src) {
        AudioSource.RADIOECHOES -> R.drawable.ic_src_echo
        AudioSource.ARCHIVE -> R.drawable.ic_src_archive
        AudioSource.OTRCAT -> R.drawable.ic_star
        else -> R.drawable.ic_src_live
    }
    val label = when (src) {
        AudioSource.RADIOECHOES -> "RadioEchoes"
        AudioSource.ARCHIVE -> "Internet Archive"
        AudioSource.OTRCAT -> "OTRCAT.com"
        else -> "Live station"
    }
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painterResource(res), contentDescription = "Playing from $label",
            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
