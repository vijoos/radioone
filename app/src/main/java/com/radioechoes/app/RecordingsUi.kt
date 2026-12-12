package com.radioechoes.app

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.delay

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

/** The record / stop button in the play window of a live station, with a running clock while recording. */
@Composable
fun RecordControl(station: Episode) {
    val ctx = LocalContext.current.applicationContext
    val active = Recorder.active
    val seconds by produceState(0L, active) {
        while (true) {
            value = if (Recorder.active) (System.currentTimeMillis() - Recorder.startedAt) / 1000 else 0L
            delay(1000)
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = { if (active) Recorder.requestStop() else Recorder.start(ctx, station) }) {
            Icon(
                if (active) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                if (active) "Stop recording" else "Record this station",
                tint = RecordRed
            )
        }
        if (active) {
            Text(
                "REC %d:%02d  ·  %.1f MB".format(seconds / 60, seconds % 60, Recorder.bytes / 1_000_000.0),
                color = RecordRed,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/** Library > Recordings: what was recorded from live stations. Tap to play; the bin deletes. */
@Composable
fun RecordingsTab() {
    val ctx = LocalContext.current.applicationContext
    val files = remember(Recorder.version, Recorder.active) { Recorder.list(ctx) }
    val eps = remember(files) { files.map { Recorder.episodeOf(it) } }
    var confirm by remember { mutableStateOf<File?>(null) }

    confirm?.let { f ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Delete this recording?") },
            text = { Text("It will be removed from your phone.") },
            confirmButton = {
                TextButton(onClick = {
                    f.delete()
                    Recorder.noteDeleted()
                    confirm = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(Modifier.fillMaxSize()) {
        if (Recorder.active) {
            item(key = "now") {
                Text(
                    "Recording ${Recorder.title} now…",
                    color = RecordRed,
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
                        listOf(whenText, "%.1f MB".format(f.length() / 1_000_000.0)).filter { it.isNotEmpty() }.joinToString("  ·  "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { confirm = f }) { Icon(Icons.Filled.Delete, "Delete recording") }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
        }
    }
}
