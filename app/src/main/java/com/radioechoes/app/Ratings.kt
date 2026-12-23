package com.radioechoes.app

import android.content.Context
import androidx.compose.runtime.mutableStateListOf

/** Your star ratings and notes on episodes (the "My best" list). The logic is in RatingCore. */
object Ratings {
    val list = mutableStateListOf<RatingCore.Rating>()
    private var app: Context? = null

    private fun prefs() = app?.getSharedPreferences("ratings", Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        app = ctx.applicationContext
        list.clear()
        list.addAll(RatingCore.decode(prefs()?.getString("list", "").orEmpty()))
    }

    fun get(id: Int): RatingCore.Rating? = list.firstOrNull { it.ep.id == id }

    fun set(ep: Episode, stars: Int, note: String) {
        replaceAll(RatingCore.upsert(list.toList(), RatingCore.Rating(ep, RatingCore.clamp(stars), note.trim(), System.currentTimeMillis())))
    }

    fun clear(id: Int) {
        replaceAll(RatingCore.remove(list.toList(), id))
    }

    /** Adds ratings from a backup for episodes that are not rated yet. */
    fun merge(incoming: List<RatingCore.Rating>) {
        val n = RatingCore.merge(list.toList(), incoming)
        if (n.size != list.size) replaceAll(n)
    }

    private fun replaceAll(n: List<RatingCore.Rating>) {
        list.clear()
        list.addAll(n)
        prefs()?.edit()?.putString("list", RatingCore.encode(n))?.apply()
    }
}
