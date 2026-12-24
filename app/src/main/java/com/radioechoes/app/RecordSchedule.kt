package com.radioechoes.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.mutableStateListOf
import androidx.core.content.ContextCompat

/**
 * Scheduled recordings of live stations. Each one is an alarm-clock style alarm (the most dependable kind on Android: it is not
 * held back by battery saving and may start a recording from the background). When it rings, the recording service starts and
 * stops by itself after the chosen length. The timing logic is in ScheduleCore.
 */
object RecSchedules {
    val list = mutableStateListOf<RecSchedule>()
    private var app: Context? = null
    private const val ACTION = "com.radioechoes.app.RECORD_ALARM"
    private const val REQ_BASE = 7000

    private fun prefs() = app?.getSharedPreferences("recsched", Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        app = ctx.applicationContext
        list.clear()
        list.addAll(ScheduleCore.decode(prefs()?.getString("list", "").orEmpty()))
        rescheduleAll()
    }

    private fun save() {
        prefs()?.edit()?.putString("list", ScheduleCore.encode(list))?.apply()
    }

    private fun alarmPending(ctx: Context, id: Int): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, REQ_BASE + id,
            Intent(ctx, RecordAlarmReceiver::class.java).setAction(ACTION).putExtra("id", id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun cancel(id: Int) {
        val ctx = app ?: return
        try {
            (ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager)?.cancel(alarmPending(ctx, id))
        } catch (e: Exception) {
            // nothing to cancel
        }
    }

    private fun arm(s: RecSchedule, after: Long = System.currentTimeMillis()) {
        val ctx = app ?: return
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancel(s.id)
        val at = ScheduleCore.nextStart(s, after) ?: return
        val op = alarmPending(ctx, s.id)
        val show = PendingIntent.getActivity(
            ctx, REQ_BASE - 1, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        var problem = ""
        // 1. an alarm-clock alarm (the most dependable)
        try {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), op)
            return
        } catch (e: Exception) {
            problem = e.javaClass.simpleName + (e.message?.let { ": $it" } ?: "")
        }
        // 2. an exact alarm, when the phone allows it
        try {
            val exactOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (exactOk) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op)
                return
            }
        } catch (e: Exception) {
            problem += " / " + e.javaClass.simpleName + (e.message?.let { ": $it" } ?: "")
        }
        // 3. an approximate alarm (it may ring a few minutes late)
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op)
            Recorder.lastMessage = "This phone only allows an approximate alarm, so the recording may start a few minutes late."
        } catch (e: Exception) {
            Recorder.lastMessage = "The phone would not set the alarm ($problem / ${e.javaClass.simpleName})."
        }
    }

    fun rescheduleAll() {
        list.toList().forEach { arm(it) }
    }

    /** Adds a schedule; false when the list is full. */
    fun add(s: RecSchedule): Boolean {
        if (list.size >= ScheduleCore.MAX_SCHEDULES) return false
        list.add(s)
        save()
        arm(s)
        return true
    }

    /**
     * Adds a one-time recording of a programme line (see [RecordPlan]). Returns null when it was added, or the reason it was not.
     * When the list is full, one-time recordings that have already happened are dropped to make room.
     */
    fun addOnce(title: String, url: String, plan: RecordPlan.Plan): String? {
        val now = System.currentTimeMillis()
        if (RecordPlan.alreadyHas(list, title, url, now)) return "That recording is already scheduled."
        if (list.size >= ScheduleCore.MAX_SCHEDULES) RecordPlan.finishedIds(list, now).forEach { remove(it) }
        val s = RecSchedule(ScheduleCore.nextId(list), title, url, plan.hour, plan.minute, plan.minutes, 0, plan.onceAtMs, true)
        return if (add(s)) null else "The list of scheduled recordings is full. Remove one in Library > Recordings."
    }

    fun remove(id: Int) {
        cancel(id)
        list.removeAll { it.id == id }
        save()
    }

    fun setEnabled(id: Int, on: Boolean) {
        val i = list.indexOfFirst { it.id == id }
        if (i < 0) return
        var s = list[i].copy(enabled = on)
        val now = System.currentTimeMillis()
        if (on && s.days == 0 && s.onceAtMs <= now) s = s.copy(onceAtMs = ScheduleCore.onceAt(s.hour, s.minute, now))
        list[i] = s
        save()
        if (on) arm(s) else cancel(id)
    }

    /** The alarm rang: line up the next one, then start recording for the chosen length. */
    fun onAlarm(ctx: Context, id: Int) {
        val i = list.indexOfFirst { it.id == id }
        if (i < 0) return
        val s = list[i]
        if (!s.enabled) return
        if (s.days == 0) {
            list[i] = s.copy(enabled = false)
            save()
        } else {
            arm(s, System.currentTimeMillis() + 60_000L)
        }
        if (Recorder.active) {
            Recorder.lastMessage = "A scheduled recording of ${s.title} was skipped because another recording was running."
            return
        }
        try {
            val go = Intent(ctx, RecordingService::class.java)
                .setAction(RecordingService.ACTION_START)
                .putExtra("url", s.url)
                .putExtra("title", s.title)
                .putExtra("maxSec", s.minutes * 60)
            ContextCompat.startForegroundService(ctx, go)
        } catch (e: Exception) {
            Recorder.lastMessage = "The scheduled recording of ${s.title} could not start (${e.message ?: "the phone refused"})."
        }
    }
}

class RecordAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("id", -1)
        if (id >= 0) RecSchedules.onAlarm(context.applicationContext, id)
    }
}

/** After the phone restarts or the app is updated, the alarms are set again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        RecSchedules.rescheduleAll()
        AntiochFollow.rescheduleAll()
        GridReminders.rearm(context.applicationContext)
    }
}
