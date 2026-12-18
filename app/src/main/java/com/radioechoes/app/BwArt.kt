package com.radioechoes.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Black and white pictures for the lock screen and the notification (the in-app covers are done by a colour filter,
 * but the system draws these itself). A grey copy of each cover is made once and kept in the cache; a cover that has
 * no grey copy yet is shown in colour the first time and is made grey in the background for next time.
 */
object BwArt {
    private var app: Context? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = HashSet<String>()
    private val client = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()
    private const val MAX_BYTES = 4_000_000
    private val gate = Semaphore(2)

    fun init(ctx: Context) {
        app = ctx.applicationContext
    }

    private fun fileFor(url: String): File? {
        val a = app ?: return null
        val dir = File(a.cacheDir, "bwart")
        dir.mkdirs()
        return File(dir, Integer.toHexString(url.hashCode()) + ".png")
    }

    /** The picture to give the system for [url]: its grey copy when there is one, otherwise the address itself. */
    fun uriFor(url: String): Uri {
        if (!Store.bwCovers) return Uri.parse(url)
        val f = fileFor(url)
        if (f != null && f.exists() && f.length() > 0) return Uri.fromFile(f)
        prefetch(url)
        return Uri.parse(url)
    }

    /** Makes the grey copy of a web picture in the background (nothing happens if it exists or is being made). */
    fun prefetch(url: String) {
        if (!Store.bwCovers || !url.startsWith("http")) return
        val f = fileFor(url) ?: return
        if (f.exists() && f.length() > 0) return
        synchronized(inFlight) { if (!inFlight.add(url)) return }
        scope.launch {
            try {
                gate.withPermit {
                    val bytes = client.newCall(Request.Builder().url(url).header("User-Agent", Site.UA).build()).execute().use { r ->
                        if (!r.isSuccessful) return@use null
                        val body = r.body ?: return@use null
                        if (body.contentLength() > MAX_BYTES) return@use null
                        body.bytes().takeIf { it.size <= MAX_BYTES }
                    } ?: return@withPermit
                    val bm = decode(bytes) ?: return@withPermit
                    save(grey(bm), f)
                }
            } catch (e: Exception) {
                // the colour picture is used instead
            } finally {
                synchronized(inFlight) { inFlight.remove(url) }
            }
        }
    }

    /** Writes a grey copy of the picture file [src] to [dst]; false if it could not be done. */
    fun greyCopy(src: File, dst: File): Boolean = try {
        val bm = decode(src.readBytes())
        if (bm == null) false else { save(grey(bm), dst); true }
    } catch (e: Exception) {
        false
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun grey(bm: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(bm.width, bm.height, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) }
        Canvas(out).drawBitmap(bm, 0f, 0f, paint)
        return out
    }

    private fun save(bm: Bitmap, f: File) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.outputStream().use { bm.compress(Bitmap.CompressFormat.PNG, 90, it) }
        tmp.renameTo(f)
    }
}
