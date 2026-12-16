package com.radioechoes.app

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** One place the dial can be tuned to: one of your channels, or a live station. */
private class DialStop(
    val key: String,
    val name: String,
    val caption: String,
    val color: Color,
    val icon: Int?,
    val channel: Station? = null,
    val live: LiveStation? = null
)

private const val DEGREES_PER_STOP = 18f

/** The front door: a big radio dial. Swipe it (or use the arrows) to tune, tap the centre to play or pause. */
@Composable
fun HomeDial(app: Context) {
    remember {
        LiveStations.load(app)
        RadioTab.init(app)
        0
    }
    val primary = MaterialTheme.colorScheme.primary
    val channelStops = Channels.stations.map { DialStop("c:" + it.key, it.name, "Channel", it.color, iconRes(app, it.icon), channel = it) }
    val liveStops = DialCore.liveStops(LiveStations.all, Store.favStations, RadioTab.lastLiveUrl)
        .map { DialStop("l:" + it.url, it.title, "Live radio", primary, R.drawable.ic_src_live, live = it) }
    val stops = channelStops + liveStops

    var turns by rememberSaveable { mutableIntStateOf(0) }
    var started by rememberSaveable { mutableIntStateOf(0) }
    // The first time the dial appears it rests on the channel that was playing last.
    LaunchedEffect(stops.size) {
        if (started == 0 && stops.isNotEmpty()) {
            val i = stops.indexOfFirst { it.channel != null && it.channel.key == Channels.current?.key }
            if (i >= 0) turns = DialCore.turnsTo(turns, i, stops.size)
            started = 1
        }
    }

    if (stops.isEmpty()) {
        Text(
            "Looking for your channels…",
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val sel = stops[DialCore.stopAt(turns, stops.size)]
    val playing = when {
        sel.channel != null -> Playback.channelMode && Playback.isPlaying && Channels.current?.key == sel.channel.key
        sel.live != null -> Playback.current?.id == sel.live.id && Playback.isPlaying
        else -> false
    }
    val rotation by animateFloatAsState(-turns * DEGREES_PER_STOP, label = "dial")
    val stepPx = with(LocalDensity.current) { 56.dp.toPx() }
    var drag by remember { mutableFloatStateOf(0f) }
    val tick = MaterialTheme.colorScheme.outline
    val ringColor = MaterialTheme.colorScheme.surfaceVariant
    val face = MaterialTheme.colorScheme.secondaryContainer

    Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(300.dp)
                .pointerInput(stops.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { drag = 0f },
                        onDragEnd = { drag = 0f }
                    ) { _, dx ->
                        drag += dx
                        val n = DialCore.stepsFor(drag, stepPx)
                        if (n != 0) {
                            turns += n
                            drag += n * stepPx
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(300.dp)) {
                val c = Offset(size.width / 2, size.height / 2)
                val r = size.minDimension / 2
                drawCircle(ringColor, radius = r)
                drawCircle(tick, radius = r - 2f, style = Stroke(width = 2f))
                rotate(rotation, pivot = c) {
                    for (i in 0 until 60) {
                        val long = i % 5 == 0
                        val a = Math.toRadians(i * 6.0 - 90.0)
                        val outer = r - 10f
                        val inner = outer - if (long) 22f else 11f
                        drawLine(
                            tick,
                            Offset(c.x + (inner * Math.cos(a)).toFloat(), c.y + (inner * Math.sin(a)).toFloat()),
                            Offset(c.x + (outer * Math.cos(a)).toFloat(), c.y + (outer * Math.sin(a)).toFloat()),
                            strokeWidth = if (long) 4f else 2f,
                            cap = StrokeCap.Round
                        )
                    }
                }
                // The pointer at the top
                drawLine(primary, Offset(c.x, 0f), Offset(c.x, 38f), strokeWidth = 8f, cap = StrokeCap.Round)
                drawCircle(face, radius = r * 0.62f)
                drawCircle(sel.color, radius = r * 0.62f, style = Stroke(width = 6f))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 70.dp)) {
                if (sel.icon != null) {
                    Icon(painterResource(sel.icon), contentDescription = null, tint = sel.color, modifier = Modifier.size(30.dp))
                }
                Text(
                    sel.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    if (playing) (if (sel.live != null && Playback.nowPlaying.isNotEmpty()) Playback.nowPlaying else "Playing now") else sel.caption,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            IconButton(onClick = { turns -= 1 }) { Icon(Icons.Filled.KeyboardArrowLeft, "Previous on the dial") }
            Box(
                Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = { playStop(app, sel) }, modifier = Modifier.size(64.dp)) {
                    Icon(
                        if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        if (playing) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            IconButton(onClick = { turns += 1 }) { Icon(Icons.Filled.KeyboardArrowRight, "Next on the dial") }
        }
        Text(
            "Swipe the dial to tune",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
        )
        Channels.status?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp))
        }
        Spacer(Modifier.height(4.dp))
    }
}

private fun playStop(app: Context, s: DialStop) {
    val ch = s.channel
    val live = s.live
    when {
        ch != null -> {
            if (Playback.channelMode && Playback.hasMedia && Channels.current?.key == ch.key) Playback.toggle() else Channels.tuneArchive(app, ch)
        }
        live != null -> Playback.playLive(live.toEpisode())
    }
}
