package com.radioechoes.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.graphics.drawable.BitmapDrawable
import android.view.View
import coil.imageLoader
import coil.request.ImageRequest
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
            Playback.connect(app)
            Handler(Looper.getMainLooper()).postDelayed({
                act(app, action)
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

        fun show(context: Context, title: String, sub: String, art: String, live: Boolean, playing: Boolean) {
            context.getSharedPreferences("widget", Context.MODE_PRIVATE).edit()
                .putString("title", title).putString("sub", sub).putString("art", art)
                .putBoolean("live", live).putBoolean("playing", playing).apply()
            draw(context)
        }

        private fun draw(context: Context) {
            val app = context.applicationContext
            val art = app.getSharedPreferences("widget", Context.MODE_PRIVATE).getString("art", "").orEmpty()
            push(app, null)
            if (art.isBlank()) return
            val request = ImageRequest.Builder(app).data(art).size(300).allowHardware(false)
                .target(onSuccess = { d ->
                    val now = app.getSharedPreferences("widget", Context.MODE_PRIVATE).getString("art", "")
                    if (now == art) push(app, (d as? BitmapDrawable)?.bitmap)
                }).build()
            app.imageLoader.enqueue(request)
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
