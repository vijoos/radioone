package com.radioechoes.app

import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val Ink = Color(0xFF1A0A09)

@Composable
fun ChannelsScreen() {
    val ctx = LocalContext.current.applicationContext
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(Unit) { Channels.ensureLoaded(ctx) }
    val stations = Channels.stations
    val cur = Channels.current
    val sel = cur ?: stations.firstOrNull()
    val accent = tone(sel?.color ?: MaterialTheme.colorScheme.primary)
    val ink = onTone(Ink)
    val here = Playback.channelMode && Playback.hasMedia
    var sleepI by remember { mutableIntStateOf(0) }
    var drag by remember { mutableFloatStateOf(0f) }
    val shape = RoundedCornerShape(28.dp)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.12f), Color.Transparent), endY = 1400f))
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        if (abs(drag) > 220f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            Channels.cycle(ctx, if (drag < 0) 1 else -1)
                        }
                    }
                ) { _, dx -> drag += dx }
            }
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Channels", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { Nav.push(Screen.Guide) }) {
                    Icon(painterResource(R.drawable.ic_list), contentDescription = "Programme guide")
                }
                Text(
                    if (here) (if (Playback.isPlaying) "● LIVE" else "● PAUSED") else "",
                    color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(6.dp))
            Channels.mergeStatus?.let { Text(it, fontSize = 12.sp, color = muted, modifier = Modifier.padding(bottom = 8.dp)) }

            val virt = cur != null && cur.key != "fav" && stations.none { it.key == cur.key }
            val tiles = stations + Channels.saved + Channels.more
            val cols = if (tiles.size <= 4) maxOf(tiles.size, 1) else (tiles.size + 1) / 2
            tiles.chunked(cols).forEachIndexed { r, group ->
                Row(
                    Modifier.fillMaxWidth().padding(top = if (r == 0) 0.dp else 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    group.forEach { st ->
                        val isMore = st.key == "more"
                        val shown = if (isMore && virt && cur != null) cur else st
                        val on = if (isMore) virt else cur?.key == st.key
                        ChTile(shown, on, Modifier.weight(1f)) {
                            when (st.key) {
                                "more" -> Nav.push(Screen.Stations)
                                "fav" -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); Channels.tuneFav(ctx) }
                                else -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); Channels.tuneArchive(ctx, st) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            val ep = Playback.current
            val building = Channels.building
            Column(
                Modifier
                    .fillMaxWidth()
                    .shadow(14.dp, shape, ambientColor = accent, spotColor = accent)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, accent.copy(alpha = 0.35f), shape)
                    .padding(14.dp)
            ) {
                val label = when {
                    building != null -> "BUILDING " + building.uppercase()
                    here -> "NOW PLAYING · " + (sel?.name ?: "").uppercase()
                    else -> "TAP PLAY TO TUNE IN"
                }
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(label, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Spacer(Modifier.height(4.dp))
                        val title = if (here && ep != null) ep.series.ifBlank { sel?.name.orEmpty() } else (sel?.name ?: "Channels")
                        Text(
                            title, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 26.sp, color = onSurface,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                            style = TextStyle(shadow = Shadow(color = accent.copy(alpha = 0.5f), blurRadius = 20f))
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (here && ep != null) ep.title else Channels.status.orEmpty(),
                            fontSize = 15.sp, color = onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        val aired = if (here && ep != null) fmtAired(ep.date) else ""
                        if (aired.isNotEmpty()) Text("Aired $aired", fontSize = 12.sp, color = muted)
                        if (here) SourceCredit(color = muted)
                    }
                    if (here && ep != null) {
                        Spacer(Modifier.width(10.dp))
                        EpisodeArt(ep, Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)))
                    }
                }
                if (building != null) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = accent)
                }
                Spacer(Modifier.height(10.dp))

                val dur = if (here) Playback.durationMs else 0L
                val pos = if (here) Playback.positionMs else 0L
                LinearProgressIndicator(
                    progress = { if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = accent, trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text(fmt(pos), fontSize = 12.sp, color = muted)
                    Spacer(Modifier.weight(1f))
                    Text(if (dur > 0) fmt(dur) else "", fontSize = 12.sp, color = muted)
                }
                Spacer(Modifier.height(8.dp))

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChSkip("−15") { Playback.skip(-15000) }
                    Box(
                        Modifier
                            .size(64.dp)
                            .shadow(14.dp, CircleShape, ambientColor = accent, spotColor = accent)
                            .clip(CircleShape)
                            .background(accent)
                            .clickable { Channels.play(ctx) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (here && Playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = "Play or pause", tint = ink, modifier = Modifier.size(32.dp)
                        )
                    }
                    ChSkip("+15") { Playback.skip(15000) }
                }
                Spacer(Modifier.height(10.dp))

                val opts = intArrayOf(0, 15, 30, 60, -1)
                val sleepLabel = when (val m = opts[sleepI]) { 0 -> ""; -1 -> "end"; else -> "${m}m" }
                val saved = ep != null && Store.isFavorite(ep.id)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChChip(if (saved) R.drawable.ic_heart else R.drawable.ic_heart_o, "Save episode",
                        if (saved) accent else onSurface, "", Modifier.weight(1f)) { if (ep != null) Store.toggleFavorite(ep) }
                    ChChip(R.drawable.ic_restart, "Restart episode", onSurface, "", Modifier.weight(1f)) { Playback.seekTo(0) }
                    ChChip(R.drawable.ic_next, "Next episode", onSurface, "", Modifier.weight(1f)) { Playback.next() }
                    ChChip(R.drawable.ic_moon, "Sleep timer", if (sleepI == 0) onSurface else accent, sleepLabel, Modifier.weight(1f)) {
                        sleepI = (sleepI + 1) % opts.size
                        val m = opts[sleepI]
                        if (m == -1) Playback.setSleepAtEnd() else Playback.setSleep(m)
                    }
                }
            }

            val nx = Playback.queue.getOrNull(Playback.queueIndex + 1)
            if (here && nx != null) {
                val mins = ((Playback.durationMs - Playback.positionMs) / 60000).coerceAtLeast(0)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("UP NEXT", color = muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(Modifier.weight(1f))
                    Text(nx.series.ifBlank { nx.title }, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(" · in " + (if (mins >= 60) "${mins / 60} h ${mins % 60} min" else "$mins min"), fontSize = 13.sp, color = muted)
                }
            }
        }
    }
}

@Composable
private fun ChTile(st: Station, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(16.dp)
    val sc = tone(st.color)
    val ink = onTone(Ink)
    Box(
        modifier
            .height(44.dp)
            .then(if (on) Modifier.shadow(10.dp, shape, ambientColor = sc, spotColor = sc) else Modifier)
            .clip(shape)
            .background(if (on) sc else MaterialTheme.colorScheme.surface)
            .then(if (on) Modifier else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(iconRes(ctx, st.icon)), contentDescription = st.name,
            tint = if (on) ink else sc, modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun ChSkip(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(46.dp)
            .clip(CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, fontWeight = FontWeight.Bold) }
}

@Composable
private fun ChChip(res: Int, desc: String, tint: Color, label: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .height(40.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(res), contentDescription = desc, tint = tint, modifier = Modifier.size(22.dp))
        if (label.isNotEmpty()) {
            Spacer(Modifier.width(4.dp))
            Text(label, fontSize = 12.sp, color = tint)
        }
    }
}

@Composable
fun GuideScreen() {
    val ctx = LocalContext.current.applicationContext
    val now = System.currentTimeMillis() / 1000
    val tf = SimpleDateFormat("h:mm a", Locale.getDefault()).apply { timeZone = AirTime.zone(LocalContext.current) }
    Column(Modifier.fillMaxSize()) {
        Header("Programme guide", onBack = { Nav.pop() })
        LazyColumn(contentPadding = PaddingValues(16.dp)) {
            item {
                Text(
                    "Tap a channel name to tune in. Times follow each channel's schedule.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(Channels.stations) { st ->
                Column(Modifier.fillMaxWidth()) {
                    val s = remember(st) { Sched.build(st.key, Channels.archiveEps(st)) }
                    val (i, off) = s.locate(now)
                    Text(
                        st.name.uppercase(), color = tone(st.color), fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                        modifier = Modifier
                            .padding(top = 16.dp, bottom = 6.dp)
                            .clickable { Nav.pop(); Channels.tuneArchive(ctx, st) }
                    )
                    var t = (now - off) * 1000
                    for (k in 0 until minOf(4, s.eps.size)) {
                        val e = s.eps[(i + k) % s.eps.size]
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Text(
                                if (k == 0) "NOW" else tf.format(Date(t)),
                                modifier = Modifier.width(76.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                color = if (k == 0) st.color else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(Modifier.weight(1f)) {
                                Text(e.series, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(
                                    e.title, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        t += e.sec() * 1000
                    }
                }
            }
        }
    }
}

@Composable
fun StationsScreen() {
    val ctx = LocalContext.current.applicationContext
    Column(Modifier.fillMaxSize()) {
        Header("More stations", onBack = { Nav.pop() })
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { StationRow(Channels.mix, "Everything in the channel catalog, shuffled") { Nav.pop(); Channels.tuneMix(ctx) } }
            item { StationRow(Channels.todayStation, "Shows first broadcast on today's date, any year") { Nav.pop(); Channels.tuneToday(ctx) } }
            items(Channels.decades) { d ->
                StationRow(Channels.decade(d), "Shows first broadcast in the ${d}s") { Nav.pop(); Channels.tuneDecade(ctx, d) }
            }
            item {
                Text(
                    "FROM RADIOECHOES.COM", fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp)
                )
            }
            items(Channels.siteGenres) { g ->
                StationRow(Channels.siteStation(g.key), "Built on your phone from this genre's series, then saved for a week") {
                    Nav.pop(); Channels.tuneSite(ctx, g.key)
                }
            }
        }
    }
}

@Composable
private fun StationRow(st: Station, desc: String, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(iconRes(ctx, st.icon)), contentDescription = null, tint = tone(st.color), modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(st.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(desc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ChannelSourcesSection() {
    val ctx = LocalContext.current
    var mode by remember { mutableStateOf(Channels.sourceMode(ctx)) }
    val options = listOf(
        "both" to "Internet Archive and RadioEchoes",
        "archive" to "Internet Archive only",
        "site" to "RadioEchoes first"
    )
    Column(Modifier.padding(horizontal = 8.dp)) {
        options.forEach { (k, label) ->
            Row(
                Modifier.fillMaxWidth().clickable { mode = k; Channels.setSourceMode(ctx, k) }.padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = mode == k, onClick = { mode = k; Channels.setSourceMode(ctx, k) })
                Text(label)
            }
        }
        Text(
            "The main channels use the first source and switch to the other if an episode will not play. Changing this rebuilds the channels in the background.",
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp
        )
    }
}
