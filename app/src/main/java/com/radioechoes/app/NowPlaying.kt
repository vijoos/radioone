package com.radioechoes.app

import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * A fallback for "what is playing now" on live stations: opens the stream briefly, asks for its metadata
 * (Icecast / Shoutcast "ICY"), reads the first title and closes again. Blocking, so call it off the main thread.
 */
object NowPlayingSniffer {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    fun title(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("Icy-MetaData", "1")
            .header("User-Agent", "RadioEchoesPersonalApp/1.0 (family use)")
            .build()
        return client.newCall(req).execute().use { r ->
            val metaInt = if (r.isSuccessful) r.header("icy-metaint")?.toIntOrNull() else null
            val body = r.body
            if (metaInt == null || body == null) "" else IcyParse.readTitle(body.byteStream(), metaInt)
        }
    }
}
