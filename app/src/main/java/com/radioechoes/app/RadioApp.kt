package com.radioechoes.app

import android.app.Application
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

class RadioApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Podcasts.init(this)
        RecSchedules.init(this)
        RecTidy.init(this)
        Boost.init(this)
        Ratings.init(this)
        AntiochFollow.init(this)
        RecTidy.run(this)
        // Shows followed on Antioch: look at the programme now, so reminders and recordings are lined up.
        if (AntiochFollow.list.isNotEmpty()) MainScope().launch { AntiochData.refresh(this@RadioApp) }
        BwArt.init(this)
        Site.init(this)
        LiveStations.load(this)
        MainScope().launch { Channels.loadCovers(this@RadioApp) }
        Playback.defaultArt = { ep -> Art.fileUri(this, Art.genreOf(ep)) }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                Store.reconcileDownloads()
            }
        }
        ContextCompat.registerReceiver(
            this, receiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED
        )
    }
}
