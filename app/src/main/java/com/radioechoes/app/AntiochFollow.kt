package com.radioechoes.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.mutableStateListOf
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.json.JSONArray
import org.json.JSONObject

/**
 * Shows followed on the Antioch station. For each upcoming episode of a followed show in the programme the app has loaded (about a day
 * and a half), it either sets a reminder (a notification two minutes before) or schedules a one-time recording, once per episode: a
 * repeat of the same episode in a "Replay" slot is skipped. It looks at the programme whenever it loads (when the app is opened, and
 * from Home or the guide), so open the app every day or two. The choosing logic is in FollowCore.
 */
object AntiochFollow {
    val list = mutableStateListOf<FollowCore.Follow>()
    private var app: Context? = null
    private val done = ArrayList<String>()

    private class Armed(val key: String, val at: Long, val text: String, val startMs: Long)
    private val armed = ArrayList<Armed>()

    private const val ACTION = "com.radioechoes.app.FOLLOW_ALARM"
    private const val REQ_BASE = 9000
    private const val CHANNEL = "followed"

    private fun prefs() = app?.getSharedPreferences("follows", Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        app = ctx.applicationContext
        val p = prefs() ?: return
        list.clear()
        list.addAll(FollowCore.decode(p.getString("list", "").orEmpty()))
        done.clear()
        try {
            val a = JSONArray(p.getString("done", "[]"))
            for (i in 0 until a.length()) done.add(a.getString(i))
        } catch (e: Exception) {
            // start empty
        }
        armed.clear()
        try {
            val a = JSONArray(p.getString("armed", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                armed.add(Armed(o.getString("k"), o.getLong("at"), o.getString("t"), o.getLong("s")))
            }
        } catch (e: Exception) {
            // start empty
        }
    }

    private fun save() {
        val p = prefs() ?: return
        val d = JSONArray()
        FollowCore.trimDone(done).forEach { d.put(it) }
        val a = JSONArray()
        armed.forEach { a.put(JSONObject().put("k", it.key).put("at", it.at).put("t", it.text).put("s", it.startMs)) }
        p.edit().putString("list", FollowCore.encode(list)).putString("done", d.toString()).putString("armed", a.toString()).apply()
    }

    fun follow(show: String, mode: Int) {
        val n = FollowCore.upsert(list.toList(), show, mode)
        list.clear()
        list.addAll(n)
        if (!FollowCore.notifies(mode)) {
            val gone = armed.filter { ShowName.key(ShowName.showOf(it.text)) == ShowName.key(show) }
            gone.forEach { cancelAlarm(it.key); done.remove(FollowCore.doneKey(FollowCore.NOTIFY, it.key)); done.remove(it.key) }
            armed.removeAll(gone.toSet())
        }
        save()
        sync()
    }

    fun unfollow(show: String) {
        val n = FollowCore.remove(list.toList(), show)
        list.clear()
        list.addAll(n)
        val gone = armed.filter { ShowName.key(ShowName.showOf(it.text)) == ShowName.key(show) }
        gone.forEach { cancelAlarm(it.key); done.remove(FollowCore.doneKey(FollowCore.NOTIFY, it.key)); done.remove(it.key) }
        armed.removeAll(gone.toSet())
        save()
    }

    /** Adds followed shows from a backup (the ones already followed keep their way of following). */
    fun mergeImported(incoming: List<FollowCore.Follow>) {
        val n = FollowCore.merge(list.toList(), incoming)
        if (n.size == list.size) return
        list.clear()
        list.addAll(n)
        save()
        sync()
    }

    /** Looks at the loaded programme and deals with the upcoming episodes of followed shows. Call on the main thread. */
    fun sync() {
        val ctx = app ?: return
        if (list.isEmpty()) return
        val now = System.currentTimeMillis()
        LiveStations.load(ctx)
        val url = LiveStations.all.firstOrNull { AntiochCore.isAntioch(it.title) && !it.standby }?.url
        var changed = false
        val waiting = armed.map { it.key }.toSet()
        for (h in FollowCore.hits(AntiochData.entries, list.toList(), now, done.toSet(), waiting)) {
            val had = done.toSet()
            if (FollowCore.notifies(h.follow.mode) && !FollowCore.isDone(FollowCore.NOTIFY, h.epKey, had, waiting)) {
                armReminder(ctx, h.epKey, h.entry, now)
                done.add(FollowCore.doneKey(FollowCore.NOTIFY, h.epKey))
                changed = true
            }
            if (url != null && FollowCore.records(h.follow.mode) && !FollowCore.isDone(FollowCore.RECORD, h.epKey, had, waiting)) {
                val ok = RecordPlan.alreadyHas(RecSchedules.list, h.entry.text, url, now) ||
                    RecSchedules.addOnce(h.entry.text, url, RecordPlan.forRow(h.entry.startMs, h.endMs, now)) == null
                if (ok) {
                    done.add(FollowCore.doneKey(FollowCore.RECORD, h.epKey))
                    changed = true
                }
            }
        }
        if (armed.removeAll { it.startMs < now - 60 * 60 * 1000L }) changed = true
        if (changed) save()
    }

    /** After the phone restarts: set the reminder alarms again. */
    fun rescheduleAll() {
        val ctx = app ?: return
        val now = System.currentTimeMillis()
        armed.filter { it.at > now }.forEach { setAlarm(ctx, it.key, it.at, it.text, it.startMs) }
    }

    private fun alarmPending(ctx: Context, key: String, text: String, startMs: Long): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, REQ_BASE + (key.hashCode() and 0xFFFF),
            Intent(ctx, FollowAlarmReceiver::class.java).setAction(ACTION).putExtra("text", text).putExtra("start", startMs),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun cancelAlarm(key: String) {
        cancelAlarm(app ?: return, key)
    }

    fun cancelAlarm(ctx: Context, key: String) {
        try {
            (ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager)?.cancel(alarmPending(ctx, key, "", 0L))
        } catch (e: Exception) {
            // nothing to cancel
        }
    }

    private fun armReminder(ctx: Context, key: String, e: AntiochSchedule.Entry, now: Long) {
        val at = FollowCore.reminderAt(e.startMs, now)
        armed.removeAll { it.key == key }
        armed.add(Armed(key, at, e.text, e.startMs))
        setAlarm(ctx, key, at, e.text, e.startMs)
    }

    fun setAlarm(ctx: Context, key: String, at: Long, text: String, startMs: Long) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val op = alarmPending(ctx, key, text, startMs)
        try {
            val exactOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (exactOk) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op)
        } catch (e: Exception) {
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op)
            } catch (e2: Exception) {
                // the phone would not set the reminder
            }
        }
    }

    /** The reminder alarm rang: show the notification. */
    fun onAlarm(ctx: Context, text: String, startMs: Long) {
        if (text.isEmpty()) return
        if (Build.VERSION.SDK_INT >= 26) {
            (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                ?.createNotificationChannel(NotificationChannel(CHANNEL, "Followed shows", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(
            ctx, REQ_BASE - 1, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        // timetable reminders carry "station\nshow"; Antioch ones carry the programme line alone
        val station = if (text.contains('\n')) text.substringBefore('\n') else ""
        val body = if (station.isEmpty()) "$text · ${AntiochCore.timeText(startMs, startMs - 60_000L)} Indian time"
        else text.substringAfter('\n') + " · " + java.text.SimpleDateFormat("h:mm a", java.util.Locale.ENGLISH).format(java.util.Date(startMs))
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_radio)
            .setContentTitle("Starting soon on " + station.ifEmpty { "Antioch OTR" })
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            val nm = NotificationManagerCompat.from(ctx)
            if (nm.areNotificationsEnabled()) nm.notify(REQ_BASE + (text.hashCode() and 0xFFFF), n)
        } catch (e: SecurityException) {
            // notifications are not allowed
        }
        armed.removeAll { it.text == text && it.startMs == startMs }
        save()
    }
}

class FollowAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AntiochFollow.onAlarm(context.applicationContext, intent.getStringExtra("text").orEmpty(), intent.getLongExtra("start", 0L))
    }
}
