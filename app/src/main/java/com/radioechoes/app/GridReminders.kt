package com.radioechoes.app

import android.content.Context

/** One-time reminders for timetable programmes, kept so that they survive a restart of the phone. */
object GridReminders {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("gridrem", Context.MODE_PRIVATE)
    private fun all(ctx: Context): Set<String> = prefs(ctx).getStringSet("list", emptySet()).orEmpty()
    private fun entry(start: Long, station: String, show: String) = "$start|$station\n$show"

    fun has(ctx: Context, start: Long, station: String, show: String) = entry(start, station, show) in all(ctx)

    fun toggle(ctx: Context, start: Long, station: String, show: String) {
        val e = entry(start, station, show)
        val set = all(ctx).filter { it.substringBefore('|').toLong() > System.currentTimeMillis() }.toSet()
        if (e in set) AntiochFollow.cancelAlarm(ctx, e) else arm(ctx, e)
        prefs(ctx).edit().putStringSet("list", if (e in set) set - e else set + e).apply()
    }

    fun rearm(ctx: Context) {
        all(ctx).filter { it.substringBefore('|').toLong() > System.currentTimeMillis() }.forEach { arm(ctx, it) }
    }

    private fun arm(ctx: Context, e: String) {
        val start = e.substringBefore('|').toLong()
        AntiochFollow.setAlarm(ctx, e, FollowCore.reminderAt(start, System.currentTimeMillis()), e.substringAfter('|'), start)
    }
}
