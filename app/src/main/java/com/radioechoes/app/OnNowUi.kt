package com.radioechoes.app

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** The time zone schedules are shown in: the phone's, or one the listener picks. */
object AirTime {
    private const val PHONE = 10_000
    private var minutes by mutableStateOf(PHONE)
    private var dst by mutableStateOf(false)
    private var loaded = false
    private fun prefs(c: Context) = c.getSharedPreferences("airtime", Context.MODE_PRIVATE)
    private fun load(c: Context) {
        if (loaded) return
        minutes = prefs(c).getInt("minutes", PHONE)
        dst = prefs(c).getBoolean("dst", false)
        loaded = true
    }

    fun zone(c: Context): TimeZone {
        load(c)
        if (minutes == PHONE) return TimeZone.getDefault()
        val total = minutes + if (dst) 60 else 0
        val a = kotlin.math.abs(total)
        return TimeZone.getTimeZone("GMT%s%02d:%02d".format(Locale.US, if (total < 0) "-" else "+", a / 60, a % 60))
    }

    @Composable
    fun Picker() {
        val c = LocalContext.current
        load(c)
        fun save(m: Int, d: Boolean) {
            minutes = m
            dst = d
            prefs(c).edit().putInt("minutes", m).putBoolean("dst", d).apply()
        }
        val own = minutes != PHONE
        val start = if (own) minutes else TimeZone.getDefault().rawOffset / 60_000
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Time zone: " + if (own) "GMT%s%d:%02d".format(Locale.US, if (minutes < 0) "-" else "+", kotlin.math.abs(minutes) / 60, kotlin.math.abs(minutes) % 60) else "phone", Modifier.weight(1f))
                TextButton(onClick = { save((start - 30).coerceAtLeast(-720), dst) }) { Text("−") }
                TextButton(onClick = { save((start + 30).coerceAtMost(840), dst) }) { Text("+") }
                if (own) TextButton(onClick = { save(PHONE, false) }) { Text("Phone") }
            }
            if (own) Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(dst, { save(minutes, it) })
                Text("Daylight saving (+1 hour)")
            }
        }
    }
}

/** With no search word, what is on now; with one, when it is next on. */
@Composable
fun AirList(q: String, header: @Composable () -> Unit = {}) {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf(1) }
    val timetables = remember { mutableStateMapOf<String, List<GridCore.Slot>>() }
    LaunchedEffect(Unit) {
        val text = ctx.assets.open("stations.csv").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val grids = LiveParse.parse(text).mapNotNull { s -> GridCore.pageFor(s.url)?.let { s.title to it } }.distinctBy { it.second }
        pending = grids.size
        for ((name, page) in grids) {
            val slots = GridCore.upcoming(gridRows(page), System.currentTimeMillis(), 400)
            if (slots.isNotEmpty()) timetables[name] = slots
            pending--
        }
    }
    val zone = AirTime.zone(ctx)
    val now = System.currentTimeMillis()
    val lines: List<Pair<String, GridCore.Slot>> =
        if (q.isEmpty()) timetables.mapNotNull { (n, l) -> l.firstOrNull()?.let { n to it } }.sortedBy { it.first }
        else timetables.flatMap { (n, l) -> l.filter { it.show.contains(q, true) && it.start < now + 7 * 86_400_000L }.map { n to it } }
            .sortedBy { it.second.start }.take(60)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        item { header() }
        item {
            if (pending > 0) Text("Reading timetables…")
            else if (lines.isEmpty()) Text("Nothing found.")
        }
        items(lines.size) { i ->
            val (station, slot) = lines[i]
            val time = SimpleDateFormat("EEE d MMM, h:mm a", Locale.ENGLISH).apply { timeZone = zone }.format(Date(slot.start))
            Column(Modifier.fillMaxWidth().clickable { Nav.push(Screen.Radio) }.padding(vertical = 8.dp)) {
                Text(slot.show)
                Text(if (q.isEmpty()) station else "$time · $station", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** All the schedules in one place. */
@Composable
fun OnNowScreen() {
    Column(Modifier.fillMaxSize()) {
        Text("Schedules", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(16.dp))
        AirList("") {
            Column {
                AirTime.Picker()
                AntiochBlock(count = 4, playable = true)
                TextButton(onClick = { Nav.push(Screen.AntiochGuide) }) { Text("Full Antioch guide") }
                Text("Pumpkin, on now", style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}
