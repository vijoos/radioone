package com.radioechoes.app

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * The station's own programme page, read at most every 30 minutes (10 after a failure) and kept in the cache folder,
 * so Home and the player share one copy and the small donation-run site is not asked more often than that.
 */
object AntiochData {
    private const val PAGE = "https://radio.macinmind.com/days.php"
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    var entries by mutableStateOf<List<AntiochSchedule.Entry>>(emptyList())
        private set
    private var nextTry = 0L
    private var busy = false

    suspend fun refresh(ctx: Context) {
        if (busy) return
        val file = File(ctx.cacheDir, "antioch_days.html")
        if (entries.isEmpty() && file.exists()) {
            val cached = withContext(Dispatchers.IO) { runCatching { AntiochSchedule.parse(file.readText()) }.getOrDefault(emptyList()) }
            if (cached.isNotEmpty()) {
                entries = cached
                runCatching { AntiochFollow.sync() }
            }
        }
        if (System.currentTimeMillis() < nextTry) return
        busy = true
        try {
            val html = withContext(Dispatchers.IO) {
                val req = Request.Builder().url(PAGE).header("User-Agent", Site.UA).build()
                client.newCall(req).execute().use { r -> if (r.isSuccessful) r.body?.string().orEmpty() else "" }
            }
            val parsed = AntiochSchedule.parse(html)
            if (parsed.isNotEmpty()) {
                entries = parsed
                runCatching { AntiochFollow.sync() }
                nextTry = System.currentTimeMillis() + 30 * 60_000L
                withContext(Dispatchers.IO) { runCatching { file.writeText(html) } }
            } else {
                nextTry = System.currentTimeMillis() + 10 * 60_000L
            }
        } catch (e: Exception) {
            nextTry = System.currentTimeMillis() + 10 * 60_000L
        } finally {
            busy = false
        }
    }
}

/** Schedules a one-time recording of one programme line, with a short message about the result. */
internal fun recordRow(ctx: Context, r: AntiochCore.Row) {
    val st = LiveStations.all.firstOrNull { AntiochCore.isAntioch(it.title) && !it.standby }
    if (st == null) {
        Toast.makeText(ctx, "The Antioch station is not in the station list.", Toast.LENGTH_LONG).show()
        return
    }
    val now = System.currentTimeMillis()
    val plan = RecordPlan.forRow(r.startMs, r.endMs, now)
    val problem = RecSchedules.addOnce(r.title, st.url, plan)
    val msg = problem ?: run {
        val day = ScheduleCore.dayWord(plan.onceAtMs, now)?.plus(" ") ?: ""
        "Scheduled: " + r.title + " · " + day + AntiochCore.clock(plan.hour, plan.minute) + " (your phone's time) · " + plan.minutes + " min"
    }
    Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
}

/**
 * The Antioch OTR programme in Indian time, one line each: the start time, then "Show - Episode (hourly heading)".
 * The time stays still; the line on the air now scrolls when it is too long, the others stay still and end in "…".
 * If the station's page cannot be read, the hourly table built into the app is shown instead.
 * On Home ([playable] = true) a tap tunes in to the station; in the live player it is only shown.
 */
@OptIn(ExperimentalFoundationApi::class)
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
            AntiochData.refresh(ctx)
            now = System.currentTimeMillis()
            delay(30_000)
        }
    }
    val rows = remember(AntiochData.entries, now / 60_000L, count) {
        AntiochSchedule.rows(AntiochData.entries, now, count).ifEmpty { AntiochCore.rows(now, count) }
    }
    Column(
        modifier
            .fillMaxWidth()
            .then(
                if (playable) Modifier.clickable {
                    val st = LiveStations.all.firstOrNull { AntiochCore.isAntioch(it.title) && !it.standby }
                    if (st != null) {
                        RadioTab.rememberLive(ctx, st.url)
                        Playback.playLive(st.toEpisode())
                    }
                } else Modifier
            )
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (playable) "Antioch OTR (tap to listen)" else "On Antioch OTR",
                modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = {
                if (!playable) Nav.showPlayer = false
                Nav.push(Screen.AntiochGuide)
            }) { Text("Guide") }
        }
        rows.forEachIndexed { idx, r ->
            Row(
                Modifier.fillMaxWidth().stripe(idx).padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    r.timeText,
                    modifier = Modifier.width(112.dp),
                    maxLines = 1,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (r.onNow) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (r.onNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    if (r.onNow) "●  " + r.name else r.name,
                    modifier = if (r.onNow) Modifier.weight(1f).basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 2000, velocity = 40.dp)
                    else Modifier.weight(1f),
                    maxLines = 1,
                    softWrap = false,
                    overflow = if (r.onNow) TextOverflow.Clip else TextOverflow.Ellipsis,
                    fontWeight = if (r.onNow) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (r.onNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = { recordRow(ctx, r) }, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Filled.FiberManualRecord,
                        contentDescription = "Record this one",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
