package com.radioechoes.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.View
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import android.widget.RemoteViews

/** Home-screen widget: what is playing, cover and controls. Tapping the name opens the app. */
class RadioWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        draw(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action?.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX) ?: return
        val app = context.applicationContext
        if (Playback.ready) {
            act(app, action)
        } else {
            // the app was closed: connect, give the last episode a moment to load, then act
            val pending = goAsync()
            // read this before connecting: connecting puts the last on-demand episode back
            val station = if (action == "play") lastStation(app) else null
            Playback.connect(app)
            Handler(Looper.getMainLooper()).postDelayed({
                if (station != null && !Playback.isPlaying) Playback.playLive(station) else act(app, action)
                pending.finish()
            }, 2500)
        }
    }

    private fun act(context: Context, action: String) {
        val live = context.getSharedPreferences("widget", Context.MODE_PRIVATE).getBoolean("live", false)
        when (action) {
            "play" -> Playback.toggle()
            "prev" -> if (live) Playback.nextLive(-1) else Playback.previous()
            "next" -> if (live) Playback.nextLive(1) else Playback.next()
            "back" -> Playback.skip(-15_000L)
            "ahead" -> Playback.skip(30_000L)
        }
    }

    companion object {
        private const val PREFIX = "com.radioechoes.app.WIDGET_"

        /** Notes what is playing, so that play on the widget can return to a live station. */
        fun remember(context: Context, ep: Episode) {
            context.getSharedPreferences("widget", Context.MODE_PRIVATE).edit()
                .putInt("lastId", ep.id).putString("lastName", ep.title).putString("lastUrl", ep.url)
                .putString("lastArt", ep.art).putBoolean("lastLive", ep.isLive).apply()
        }

        private fun lastStation(context: Context): Episode? {
            val p = context.getSharedPreferences("widget", Context.MODE_PRIVATE)
            if (!p.getBoolean("lastLive", false)) return null
            val id = p.getInt("lastId", 0)
            return LiveStations.all.firstOrNull { it.toEpisode().id == id }?.toEpisode()
                ?: Episode(id, p.getString("lastName", "").orEmpty(), url = p.getString("lastUrl", "").orEmpty(), art = p.getString("lastArt", "").orEmpty())
        }

        fun show(context: Context, title: String, sub: String, art: Pair<String, Int>, live: Boolean, playing: Boolean) {
            context.getSharedPreferences("widget", Context.MODE_PRIVATE).edit()
                .putString("title", title).putString("sub", sub).putString("art", art.first).putInt("genreArt", art.second)
                .putBoolean("live", live).putBoolean("playing", playing).apply()
            draw(context)
        }

        private fun draw(context: Context) {
            val app = context.applicationContext
            val p = app.getSharedPreferences("widget", Context.MODE_PRIVATE)
            val pic = p.getString("art", "").orEmpty() to p.getInt("genreArt", 0)
            push(app, null)
            if (pic.second == 0) return
            MainScope().launch {
                val cover = Pictures.bitmap(app, pic)
                if (p.getString("art", "").orEmpty() == pic.first && p.getInt("genreArt", 0) == pic.second) push(app, cover)
            }
        }

        private fun push(context: Context, cover: android.graphics.Bitmap?) {
            val prefs = context.getSharedPreferences("widget", Context.MODE_PRIVATE)
            val views = RemoteViews(context.packageName, R.layout.widget)
            views.setTextViewText(R.id.widget_title, prefs.getString("title", "").orEmpty().ifBlank { "Radio One" })
            views.setTextViewText(R.id.widget_sub, prefs.getString("sub", ""))
            if (cover != null) views.setImageViewBitmap(R.id.widget_cover, cover)
            else views.setImageViewResource(R.id.widget_cover, context.applicationInfo.icon)
            views.setImageViewResource(R.id.widget_play, if (prefs.getBoolean("playing", false)) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
            val skip = if (prefs.getBoolean("live", false)) View.GONE else View.VISIBLE
            views.setViewVisibility(R.id.widget_back, skip)
            views.setViewVisibility(R.id.widget_ahead, skip)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), flags)
            views.setOnClickPendingIntent(R.id.widget_title, open)
            views.setOnClickPendingIntent(R.id.widget_cover, open)
            listOf(R.id.widget_prev to "prev", R.id.widget_back to "back", R.id.widget_play to "play", R.id.widget_ahead to "ahead", R.id.widget_next to "next")
                .forEachIndexed { i, (id, name) ->
                    val tap = Intent(context, RadioWidget::class.java).setAction(PREFIX + name)
                    views.setOnClickPendingIntent(id, PendingIntent.getBroadcast(context, i + 1, tap, flags))
                }
            AppWidgetManager.getInstance(context).updateAppWidget(ComponentName(context, RadioWidget::class.java), views)
        }
    }
}
