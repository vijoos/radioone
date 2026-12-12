package com.radioechoes.app

import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/*
 * Recording a live station: the parts that need no Android classes (file names, copying the stream).
 */
object RecordingCore {
    const val MAX_BYTES = 2_000_000_000L     // stop a recording at about 2 GB (roughly 9 hours of music-quality radio)
    const val MIN_FREE_BYTES = 200_000_000L  // and stop when the phone has less than about 200 MB free

    /** The file extension for what the station sends ("audio/mpeg" -> mp3). Defaults to mp3. */
    fun extensionFor(contentType: String?, url: String): String {
        val ct = contentType.orEmpty().lowercase()
        return when {
            ct.contains("aacp") || ct.contains("aac") -> "aac"
            ct.contains("ogg") || ct.contains("opus") -> "ogg"
            ct.contains("mpeg") || ct.contains("mp3") -> "mp3"
            url.lowercase().substringBefore('?').endsWith(".aac") -> "aac"
            else -> "mp3"
        }
    }

    /** A safe file name such as "Antioch_OTR_2026-12-12_1516.mp3". */
    fun fileName(station: String, whenMs: Long, ext: String, zone: ZoneId = ZoneId.systemDefault()): String {
        val clean = station.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').take(40).ifEmpty { "Radio" }
        val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm").format(Instant.ofEpochMilli(whenMs).atZone(zone))
        return "${clean}_$stamp.$ext"
    }

    /** Seconds as a clock: 23:41, or 1:02:03 for an hour or more. */
    fun clock(seconds: Long): String {
        val s = maxOf(0L, seconds)
        return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
    }

    /** What to show for a recording: "Antioch OTR" and a readable time, taken back from the file name. */
    fun titleFromFileName(name: String): Pair<String, String> {
        val m = Regex("^(.*)_(\\d{4})-(\\d{2})-(\\d{2})_(\\d{2})(\\d{2})\\.[A-Za-z0-9]+$").find(name)
            ?: return name.substringBeforeLast('.').replace('_', ' ') to ""
        val (station, y, mo, d, h, mi) = m.destructured
        return station.replace('_', ' ') to "$y.$mo.$d $h:$mi"
    }

    /**
     * Copies a stream into a file until it ends, [stop] says so, or [maxBytes] is reached.
     * Returns the number of bytes copied. [onBytes] gets the running total.
     */
    fun copy(
        input: InputStream,
        out: OutputStream,
        stop: () -> Boolean,
        maxBytes: Long = MAX_BYTES,
        onBytes: (Long) -> Unit = {}
    ): Long {
        val buf = ByteArray(16 * 1024)
        var total = 0L
        while (!stop() && total < maxBytes) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            total += n
            onBytes(total)
        }
        out.flush()
        return total
    }
}
