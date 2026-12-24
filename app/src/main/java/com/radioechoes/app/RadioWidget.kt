package com.radioechoes.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews

/** Home-screen widget: what is playing, with play/pause. Tapping the name opens the app. */
class RadioWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        draw(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != TOGGLE) return
        val app = context.applicationContext
        if (Playback.ready) {
            Playback.toggle()
        } else {
            // the app was closed: connect, give the last episode a moment to load, then play
            val pending = goAsync()
            Playback.connect(app)
            Handler(Looper.getMainLooper()).postDelayed({
                Playback.toggle()
                pending.finish()
            }, 2500)
        }
    }

    companion object {
        private const val TOGGLE = "com.radioechoes.app.WIDGET_TOGGLE"

        fun show(context: Context, title: String, playing: Boolean) {
            context.getSharedPreferences("widget", Context.MODE_PRIVATE).edit()
                .putString("title", title).putBoolean("playing", playing).apply()
            draw(context)
        }

        private fun draw(context: Context) {
            val prefs = context.getSharedPreferences("widget", Context.MODE_PRIVATE)
            val views = RemoteViews(context.packageName, R.layout.widget)
            val title = prefs.getString("title", "").orEmpty()
            views.setTextViewText(R.id.widget_title, title.ifBlank { "Radio One" })
            views.setTextViewText(R.id.widget_play, if (prefs.getBoolean("playing", false)) "❚❚" else "▶")
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            views.setOnClickPendingIntent(R.id.widget_title, PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), flags))
            val toggle = Intent(context, RadioWidget::class.java).setAction(TOGGLE)
            views.setOnClickPendingIntent(R.id.widget_play, PendingIntent.getBroadcast(context, 1, toggle, flags))
            AppWidgetManager.getInstance(context).updateAppWidget(ComponentName(context, RadioWidget::class.java), views)
        }
    }
}
