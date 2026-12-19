package com.radioechoes.app

import android.widget.Toast
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val RecordRed = Color(0xFFE5484D)

/** Shows a message from the recorder (saved, stopped, ...) as a toast. */
@Composable
fun RecorderMessages() {
    val ctx = LocalContext.current
    LaunchedEffect(Recorder.lastMessage) {
        Recorder.lastMessage?.let {
            Toast.makeText(ctx, it, Toast.LENGTH_LONG).show()
            Recorder.lastMessage = null
        }
    }
}

/** The Record pill in the play window of a live station; while recording it turns red and shows the running time. */
@Composable
fun RecordPill(station: Episode) {
    val ctx = LocalContext.current.applicationContext
    val active = Recorder.active
    val seconds by produceState(0L, active) {
        while (true) {
            value = if (Recorder.active) (System.currentTimeMillis() - Recorder.startedAt) / 1000 else 0L
            delay(1000)
        }
    }
    val red = tone(RecordRed)
    val onRed = onTone(Color.White)
    FilledTonalButton(
        onClick = { if (active) Recorder.requestStop() else Recorder.start(ctx, station) },
        shape = RoundedCornerShape(50),
        colors = if (active) {
            ButtonDefaults.filledTonalButtonColors(containerColor = red, contentColor = onRed)
        } else {
            ButtonDefaults.filledTonalButtonColors()
        }
    ) {
        Icon(
            if (active) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
            null,
            tint = if (active) onRed else red
        )
        Spacer(Modifier.width(6.dp))
        Text(if (active) "Stop  " + RecordingCore.clock(seconds) else "Record")
    }
}

/** Library > Recordings: what was recorded from live stations. Tap to play; the bin deletes. */
@Composable
fun RecordingsTab() {
    val ctx = LocalContext.current.applicationContext
    val files = remember(Recorder.version, Recorder.active) { Recorder.list(ctx) }
    val eps = remember(files) { files.map { Recorder.episodeOf(it) } }
    var confirm by remember { mutableStateOf<File?>(null) }

    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf<File?>(null) }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val src = saving
        saving = null
        if (uri != null && src != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        ctx.contentResolver.openOutputStream(uri)?.use { out -> src.inputStream().use { it.copyTo(out) } }
                        true
                    } catch (e: Exception) {
                        false
                    }
                }
                Toast.makeText(ctx, if (ok) "Saved a copy." else "The copy could not be saved.", Toast.LENGTH_LONG).show()
            }
        }
    }

    confirm?.let { f ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Delete this recording?") },
            text = { Text("It will be removed from your phone.") },
            confirmButton = {
                TextButton(onClick = {
                    Recorder.delete(f)
                    confirm = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "scheduled") { ScheduledSection() }
        if (Recorder.active) {
            item(key = "now") {
                Text(
                    "Recording ${Recorder.title} now…",
                    color = tone(RecordRed),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }
        if (files.isEmpty()) {
            item(key = "none") {
                Center {
                    Text(
                        "Nothing recorded yet. Open a live station and tap the red record button.",
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        itemsIndexed(files, key = { _, f -> f.name }) { i, f ->
            val (station, whenText) = RecordingCore.titleFromFileName(f.name)
            val seconds by produceState<Long?>(null, f.name) { value = withContext(Dispatchers.IO) { Recorder.lengthSeconds(f) } }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { Playback.play(eps, i) }
                    .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(station, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text(
                        listOf(whenText, seconds?.let { RecordingCore.clock(it) }.orEmpty(), "%.1f MB".format(f.length() / 1_000_000.0))
                            .filter { it.isNotEmpty() }.joinToString("  ·  "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = {
                    try {
                        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
                        val send = Intent(Intent.ACTION_SEND)
                            .setType("audio/*")
                            .putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        ctx.startActivity(Intent.createChooser(send, "Share recording").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (e: Exception) {
                        Toast.makeText(ctx, "This recording could not be shared.", Toast.LENGTH_LONG).show()
                    }
                }) { Icon(Icons.Filled.Share, "Share recording") }
                IconButton(onClick = {
                    saving = f
                    saveLauncher.launch(f.name)
                }) { Icon(Icons.Filled.SaveAlt, "Save a copy") }
                IconButton(onClick = { confirm = f }) { Icon(Icons.Filled.Delete, "Delete recording") }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
        }
    }
}

/** The list of scheduled recordings at the top of Library > Recordings, with the button to add one. */
@Composable
private fun ScheduledSection() {
    var adding by remember { mutableStateOf(false) }
    if (adding) ScheduleDialog { adding = false }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Scheduled recordings", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = { adding = true }) { Text("+ Schedule") }
        }
        val items = RecSchedules.list.toList()
        if (items.isEmpty()) {
            Text(
                "Nothing scheduled. Tap + Schedule to record a live station at a set time.",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items.forEach { s -> ScheduleRow(s) }
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun ScheduleRow(s: RecSchedule) {
    val next = remember(s.enabled, s.onceAtMs, s.days, s.hour, s.minute) {
        ScheduleCore.nextStart(s, System.currentTimeMillis())?.let {
            "Next: " + DateTimeFormatter.ofPattern("EEE d MMM HH:mm").format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()))
        } ?: (if (s.enabled) "Finished" else "Off")
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            Text(
                ScheduleCore.describe(s) + "  ·  " + next,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = { RecSchedules.setEnabled(s.id, !s.enabled) }) { Text(if (s.enabled) "On" else "Off") }
        IconButton(onClick = { RecSchedules.remove(s.id) }) { Icon(Icons.Filled.Delete, "Delete schedule") }
    }
}

/** Choose a station, a start time, a length and the days, then Save. */
@Composable
private fun ScheduleDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current.applicationContext
    var station by remember { mutableStateOf<LiveStation?>(null) }
    var menu by remember { mutableStateOf(false) }
    var hour by remember { mutableStateOf(20) }
    var minute by remember { mutableStateOf(0) }
    var lenIndex by remember { mutableStateOf(1) }
    var days by remember { mutableStateOf(0) }
    val lengths = listOf(15, 30, 60, 120)
    val stations = remember(LiveStations.all) {
        LiveStations.all.filter { !it.standby && !it.url.lowercase().contains(".m3u8") }.sortedBy { it.title.lowercase() }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Schedule a recording") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedButton(onClick = { menu = true }) { Text(station?.title ?: "Choose a station") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    stations.forEach { st ->
                        DropdownMenuItem(text = { Text(st.title) }, onClick = { station = st; menu = false })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    Text("Start at ")
                    TextButton(onClick = { hour = (hour + 23) % 24 }) { Text("−") }
                    Text("%02d".format(hour), fontWeight = FontWeight.Bold)
                    TextButton(onClick = { hour = (hour + 1) % 24 }) { Text("+") }
                    Text(":")
                    TextButton(onClick = { minute = (minute + 55) % 60 }) { Text("−") }
                    Text("%02d".format(minute), fontWeight = FontWeight.Bold)
                    TextButton(onClick = { minute = (minute + 5) % 60 }) { Text("+") }
                }
                Text("Record for", modifier = Modifier.padding(top = 4.dp))
                ChoiceRow(listOf("15 min", "30 min", "1 hour", "2 hours"), lenIndex) { lenIndex = it }
                Text("Repeat on", modifier = Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    for (d in 0..3) PillButton(ScheduleCore.DAY_NAMES[d], (days and (1 shl d)) != 0) { days = days xor (1 shl d) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                    for (d in 4..6) PillButton(ScheduleCore.DAY_NAMES[d], (days and (1 shl d)) != 0) { days = days xor (1 shl d) }
                }
                Text(
                    "No day chosen means once, the next time that clock time comes round.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = station != null,
                onClick = {
                    val st = station ?: return@TextButton
                    val now = System.currentTimeMillis()
                    val s = RecSchedule(
                        ScheduleCore.nextId(RecSchedules.list), st.title, st.url, hour, minute, lengths[lenIndex], days,
                        if (days == 0) ScheduleCore.onceAt(hour, minute, now) else 0L, true
                    )
                    if (!RecSchedules.add(s)) {
                        Toast.makeText(ctx, "You can schedule up to ${ScheduleCore.MAX_SCHEDULES} recordings. Delete one first.", Toast.LENGTH_LONG).show()
                    }
                    onClose()
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}
