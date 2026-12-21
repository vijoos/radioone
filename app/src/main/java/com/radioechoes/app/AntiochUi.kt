package com.radioechoes.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * The Antioch OTR programme in Indian time: what is on now and what comes next, one line each.
 * On Home ([playable] = true) a tap tunes in to the station; in the live player it is only shown.
 */
@Composable
fun AntiochBlock(count: Int, playable: Boolean, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current.applicationContext
    remember {
        LiveStations.load(ctx)
        0
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }
    val rows = remember(now / 60_000L, count) { AntiochCore.rows(now, count) }
    Column(
        modifier
            .fillMaxWidth()
            .then(
                if (playable) Modifier.clickable {
                    val st = LiveStations.all.firstOrNull { AntiochCore.isAntioch(it.title) && !it.standby && it.url.contains("macinmind") }
                        ?: LiveStations.all.firstOrNull { AntiochCore.isAntioch(it.title) && !it.standby }
                    if (st != null) {
                        RadioTab.rememberLive(ctx, st.url)
                        Playback.playLive(st.toEpisode())
                    }
                } else Modifier
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            if (playable) "Antioch OTR · Indian time (tap to listen)" else "On Antioch OTR · Indian time",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        rows.forEach { r ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    r.timeText,
                    modifier = Modifier.width(112.dp),
                    maxLines = 1,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (r.onNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    if (r.onNow) r.name + "  ● now" else r.name,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (r.onNow) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (r.onNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
