package com.radioechoes.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import coil.imageLoader
import coil.request.ImageRequest

/** The picture Now Playing would show: the cover's address (may be blank) and the genre art to fall back on. */
object Pictures {
    fun of(ctx: Context, ep: Episode, liveText: String): Pair<String, Int> {
        val show = if (ep.isLive) ShowName.showOf(liveText) else ""
        if (show.isNotBlank()) {
            val genre = SeriesDirectory.genreOf(show) ?: WrwCore.genreOf(show)
            val cover = Art.coverFor(show)
            if (cover.isNotBlank() || genre.isNotBlank()) return cover to Art.coverRes(ctx, Art.key(genre))
        }
        return Art.artOf(ep) to Art.coverRes(ctx, Art.key(Art.genreOf(ep)))
    }

    /** A small copy of the cover, or of the genre art when there is no cover or it will not load. */
    suspend fun bitmap(ctx: Context, pic: Pair<String, Int>): Bitmap? {
        suspend fun load(data: Any): Bitmap? = (ctx.imageLoader.execute(
            ImageRequest.Builder(ctx).data(data).size(300).allowHardware(false).build()
        ).drawable as? BitmapDrawable)?.bitmap
        return (if (pic.first.isBlank()) null else load(pic.first)) ?: load(pic.second)
    }
}
