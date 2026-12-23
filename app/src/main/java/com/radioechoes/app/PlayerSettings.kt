package com.radioechoes.app

import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Whether Now Playing opens by itself when you start something (on by default). */
object PlayerPrefs {
    var openOnStart by mutableStateOf(true)
        private set

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("playerprefs", Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        openOnStart = prefs(ctx).getBoolean("openOnStart", true)
    }

    fun choose(ctx: Context, open: Boolean) {
        openOnStart = open
        prefs(ctx).edit().putBoolean("openOnStart", open).apply()
    }
}

/** Volume boost for quiet recordings, using Android's loudness enhancer on the player's audio. */
object Boost {
    val LABELS = listOf("Off", "Low", "Medium", "High")
    private val GAIN_MB = intArrayOf(0, 300, 600, 900) // millibels: 100 = 1 dB

    var index by mutableIntStateOf(0)
        private set
    private var enhancer: LoudnessEnhancer? = null

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("playerprefs", Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        index = prefs(ctx).getInt("boost", 0).coerceIn(0, LABELS.lastIndex)
    }

    fun choose(ctx: Context, i: Int) {
        index = i.coerceIn(0, LABELS.lastIndex)
        prefs(ctx).edit().putInt("boost", index).apply()
        apply()
    }

    /** Called by the playback service with the player's audio session; the boost follows the player. */
    fun attach(sessionId: Int) {
        release()
        if (sessionId == 0) return
        enhancer = try {
            LoudnessEnhancer(sessionId)
        } catch (e: Exception) {
            null
        }
        apply()
    }

    fun release() {
        try {
            enhancer?.release()
        } catch (e: Exception) {
            // already gone
        }
        enhancer = null
    }

    private fun apply() {
        val en = enhancer ?: return
        try {
            en.setTargetGain(GAIN_MB[index])
            en.enabled = index > 0
        } catch (e: Exception) {
            // the phone does not support it
        }
    }
}
