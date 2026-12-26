package com.radioechoes.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** The Antioch programme for the next day and a half, in Indian time: filter by show, follow a show, record one episode. */
@Composable
fun AntiochGuideScreen() {
    val ctx = LocalContext.current.applicationContext
    remember {
        LiveStations.load(ctx)
        0
    }
    var filter by rememberSaveable { mutableStateOf("") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            AntiochData.refresh(ctx)
            now = System.currentTimeMillis()
            delay(30_000)
        }
    }
    val days = remember(AntiochData.entries, now / 60_000L, filter) { GuideCore.days(AntiochData.entries, now, filter) }
    var followFor by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        Header("Antioch guide", onBack = { Nav.pop() })
        Text(
            "Indian time. The star follows a show; the dot records one episode.",
            modifier = Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            singleLine = true,
            label = { Text("Show name") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
        )
        if (AntiochFollow.list.isNotEmpty()) {
            Text(
                "Following: " + AntiochFollow.list.joinToString(", ") { it.show + if (it.mode == FollowCore.RECORD) " (record)" else " (notify)" },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (days.isEmpty()) {
            Center {
                Text(
                    when {
                        AntiochData.entries.isEmpty() -> "Loading the schedule…"
                        filter.isBlank() -> "The schedule on the station's page is out of date. Try again later."
                        else -> "No show matches that name."
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                days.forEach { d ->
                    item(key = "day:" + d.label) { SectionTitle(d.label) }
                    itemsIndexed(d.rows, key = { _, r -> r.startMs }) { i, r ->
                        val followed = FollowCore.modeOf(AntiochFollow.list.toList(), r.show) != null
                        Row(
                            Modifier.fillMaxWidth().stripe(i).padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                r.timeText,
                                modifier = Modifier.width(76.dp),
                                maxLines = 1,
                                fontWeight = if (r.onNow) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (r.onNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (r.onNow) "●  " + r.text else r.text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (r.onNow) FontWeight.SemiBold else FontWeight.Normal
                                )
                                if (r.category.isNotBlank()) {
                                    Text(
                                        r.category,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = { followFor = r.show }, modifier = Modifier.size(40.dp)) {
                                Icon(
                                    if (followed) Icons.Filled.Star else Icons.Filled.StarBorder,
                                    contentDescription = if (followed) "Following this show" else "Follow this show",
                                    tint = if (followed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { recordRow(ctx, AntiochCore.Row(r.startMs, r.endMs, r.text, r.timeText, r.onNow, title = r.text)) },
                                modifier = Modifier.size(40.dp)
                            ) {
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
        }
    }
    followFor?.let { show -> FollowDialog(show) { followFor = null } }
}

/** Choose how to follow a show on the Antioch station (or stop following it). */
@Composable
fun FollowDialog(show: String, onDismiss: () -> Unit) {
    val current = FollowCore.modeOf(AntiochFollow.list.toList(), show)
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false),
        title = { Text("Follow " + show) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Each new episode of this show is handled once; a repeat of the same episode is skipped. Open the app every day or two so it can look ahead.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(4.dp))
                val notify = current != null && FollowCore.notifies(current)
                val record = current != null && FollowCore.records(current)
                val set: (Boolean, Boolean) -> Unit = { n, r ->
                    val mode = FollowCore.modeFor(n, r)
                    if (mode == null) AntiochFollow.unfollow(show) else AntiochFollow.follow(show, mode)
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("Notify me before it starts", Modifier.weight(1f))
                    Switch(checked = notify, onCheckedChange = { set(it, record) })
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("Record it", Modifier.weight(1f))
                    Switch(checked = record, onCheckedChange = { set(notify, it) })
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

/** Give an episode 1 to 5 stars and an optional note. */
@Composable
fun RatingDialog(ep: Episode, onDismiss: () -> Unit) {
    val existing = Ratings.get(ep.id)
    var stars by remember { mutableIntStateOf(existing?.stars ?: 0) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rate this episode") },
        text = {
            Column {
                Text(ep.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.Center) {
                    (1..5).forEach { n ->
                        IconButton(onClick = { stars = n }) {
                            Icon(
                                if (n <= stars) Icons.Filled.Star else Icons.Filled.StarBorder,
                                contentDescription = "$n stars",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(enabled = stars > 0, onClick = {
                Ratings.set(ep, stars, note)
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (existing != null) {
                    TextButton(onClick = {
                        Ratings.clear(ep.id)
                        onDismiss()
                    }) { Text("Remove") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

/** Library > My best: rated episodes, highest stars first, each with its note. */
@Composable
fun RatedTab() {
    val best = RatingCore.best(Ratings.list.toList())
    if (best.isEmpty()) {
        Center {
            Text(
                "Rate an episode with the star at the top of Now Playing, and your best ones will be listed here.",
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp)
            )
        }
        return
    }
    val eps = best.map { it.ep }
    LazyColumn(Modifier.fillMaxSize()) {
        itemsIndexed(best, key = { _, r -> "rt:" + r.ep.id }) { i, r ->
            Column {
                EpisodeRow(r.ep, eps, i)
                Text(
                    RatingCore.starsText(r.stars) + if (r.note.isNotBlank()) " · " + r.note else "",
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
