package com.radioechoes.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.StatFs
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request

/** Recordings of live stations: what the screens look at, and the helpers to list, play and delete them. */
object Recorder {
    private const val REC_ID_BASE = -1_600_000_000

    var active by mutableStateOf(false)
        private set
    var title by mutableStateOf("")
        private set
    var startedAt by mutableLongStateOf(0L)
        private set

    /** Goes up whenever the list of saved recordings changes, so the Library redraws. */
    var version by mutableIntStateOf(0)
        private set

    /** A short message for the screen to show (and then clear). */
    var lastMessage by mutableStateOf<String?>(null)

    @Volatile var bytes: Long = 0L

    /** When a scheduled recording must stop (0 = no limit: it runs until stopped). */
    @Volatile var stopAtMs: Long = 0L

    fun timeUp(): Boolean = stopAtMs > 0 && System.currentTimeMillis() >= stopAtMs
    @Volatile var stopFlag = false
    @Volatile var call: Call? = null

    private val main = Handler(Looper.getMainLooper())

    fun dir(ctx: Context): File = File(ctx.filesDir, "recordings").also { it.mkdirs() }

    /** Starts recording a live station (one recording at a time). */
    fun start(ctx: Context, station: Episode, maxSeconds: Int = 0) {
        if (active) return
        if (station.url.lowercase().contains(".m3u8")) {
            lastMessage = "This station can't be recorded (it sends a playlist, not a plain stream)."
            return
        }
        val i = Intent(ctx, RecordingService::class.java)
            .setAction(RecordingService.ACTION_START)
            .putExtra("url", station.url)
            .putExtra("title", station.title)
            .putExtra("maxSec", maxSeconds)
        ContextCompat.startForegroundService(ctx, i)
    }

    /** Asks the recording to stop; the file is kept. */
    fun requestStop() {
        stopFlag = true
        call?.cancel()
    }

    internal fun begin(station: String, maxSeconds: Int = 0) {
        stopFlag = false
        stopAtMs = if (maxSeconds > 0) System.currentTimeMillis() + maxSeconds * 1000L else 0L
        bytes = 0L
        title = station
        startedAt = System.currentTimeMillis()
        active = true
    }

    internal fun finish(message: String?) {
        main.post {
            active = false
            version++
            if (message != null) lastMessage = message
        }
    }

    /** Deletes a recording (and the small note that holds its length). */
    fun delete(f: File) {
        f.delete()
        File(f.path + ".len").delete()
        version++
    }

    /** How long a recording is, in seconds: from the note written when it was saved, else read from the audio file. */
    fun lengthSeconds(f: File): Long? {
        try {
            val note = File(f.path + ".len")
            if (note.exists()) note.readText().trim().toLongOrNull()?.let { return it }
        } catch (e: Exception) {
            // fall through to reading the file itself
        }
        return try {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(f.path)
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { it / 1000 }
            } finally {
                r.release()
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Saved recordings, newest first. */
    fun list(ctx: Context): List<File> =
        (dir(ctx).listFiles()?.filter { it.isFile && it.length() > 0 && it.extension.lowercase() in setOf("mp3", "aac", "ogg") } ?: emptyList())
            .sortedByDescending { it.lastModified() }

    /** A saved recording as something the player can play. */
    fun episodeOf(f: File): Episode {
        val (station, whenText) = RecordingCore.titleFromFileName(f.name)
        return Episode(
            id = REC_ID_BASE - (f.name.hashCode() and 0xfffff),
            title = if (whenText.isNotEmpty()) "$station · $whenText" else station,
            series = "Recordings",
            url = Uri.fromFile(f).toString()
        )
    }
}

/** Keeps recording going when the app is in the background; copies the station's stream into a file. */
class RecordingService : Service() {
    companion object {
        const val ACTION_START = "com.radioechoes.app.RECORD_START"
        const val ACTION_STOP = "com.radioechoes.app.RECORD_STOP"
        private const val CHANNEL = "recording"
        private const val NOTE_ID = 4242
        private const val UA = "RadioEchoesPersonalApp/1.0 (family use)"
        private val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private var worker: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> Recorder.requestStop()
            ACTION_START -> {
                val url = intent?.getStringExtra("url").orEmpty()
                val title = intent?.getStringExtra("title").orEmpty().ifEmpty { "Radio" }
                val maxSec = intent?.getIntExtra("maxSec", 0) ?: 0
                goForeground(title)
                if (worker?.isAlive != true && url.isNotEmpty()) {
                    Recorder.begin(title, maxSec)
                    worker = Thread { record(url, title) }.also { it.start() }
                }
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun goForeground(title: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Recording", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(
            this, 1, Intent(this, RecordingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val open = PendingIntent.getActivity(
            this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val note = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_radio)
            .setContentTitle("Recording")
            .setContentText(title)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(0, "Stop", stop)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTE_ID, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTE_ID, note)
        }
    }

    private fun lowSpace(): Boolean = try {
        StatFs(Recorder.dir(this).path).availableBytes < RecordingCore.MIN_FREE_BYTES
    } catch (e: Exception) {
        false
    }

    private fun record(url: String, title: String) {
        var file: File? = null
        var out: FileOutputStream? = null
        var written = 0L
        var failures = 0
        var note: String? = null
        try {
            while (!Recorder.stopFlag && !Recorder.timeUp() && failures < 6) {
                if (written >= RecordingCore.MAX_BYTES) {
                    note = "Recording stopped: it reached the size limit."
                    break
                }
                if (lowSpace()) {
                    note = "Recording stopped: the phone is nearly out of space."
                    break
                }
                val call = client.newCall(Request.Builder().url(url).header("User-Agent", UA).build())
                Recorder.call = call
                var got = 0L
                try {
                    call.execute().use { r ->
                        if (!r.isSuccessful) throw IOException("The station answered with error ${r.code}")
                        val body = r.body ?: throw IOException("The station sent nothing")
                        if (file == null) {
                            val ext = RecordingCore.extensionFor(r.header("Content-Type"), url)
                            val f = File(Recorder.dir(this), RecordingCore.fileName(title, Recorder.startedAt, ext))
                            file = f
                            out = FileOutputStream(f, true)
                        }
                        val base = written
                        got = RecordingCore.copy(
                            body.byteStream(), out!!,
                            stop = { Recorder.stopFlag || Recorder.timeUp() || lowSpace() },
                            maxBytes = RecordingCore.MAX_BYTES - base,
                            onBytes = { Recorder.bytes = base + it }
                        )
                    }
                } catch (e: IOException) {
                    if (Recorder.stopFlag) break
                }
                written += got
                if (got > 0) failures = 0 else failures++
                if (!Recorder.stopFlag && failures > 0) Thread.sleep(3000)
            }
            if (Recorder.timeUp() && note == null) note = "Scheduled recording finished."
            if (failures >= 6 && !Recorder.stopFlag) note = "Recording stopped: the station stopped responding."
        } catch (e: Exception) {
            note = "Recording stopped: ${e.message ?: "something went wrong"}."
        } finally {
            try {
                out?.close()
            } catch (e: IOException) {
                // nothing more to do
            }
            val f = file
            val saved = f != null && f.exists() && f.length() > 10_000
            if (f != null && f.exists() && !saved) f.delete()
            if (saved && f != null) {
                try {
                    File(f.path + ".len").writeText(((System.currentTimeMillis() - Recorder.startedAt) / 1000).toString())
                } catch (e: IOException) {
                    // the length is then read from the audio file instead
                }
            }
            Recorder.call = null
            Recorder.finish(
                when {
                    saved -> (note ?: "Recording saved.") + " Find it in Library > Recordings."
                    else -> note ?: "Nothing was recorded."
                }
            )
            if (saved) {
                val app = applicationContext
                android.os.Handler(android.os.Looper.getMainLooper()).post { RecTidy.run(app) }
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        Recorder.requestStop()
        super.onDestroy()
    }
}
