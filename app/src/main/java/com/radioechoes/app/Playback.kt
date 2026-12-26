package com.radioechoes.app

import android.net.Uri
import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where the audio that is playing right now comes from (shown as a small icon in the play window). */
enum class AudioSource { NONE, RADIOECHOES, ARCHIVE, LIVE, OTRCAT }

/** The app's remote control for the background player. */
object Playback {
    private var controller: MediaController? = null
    private var connecting = false
    private var pending: (() -> Unit)? = null
    private val queueMap = HashMap<Int, Episode>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // Live stations: stations tried in one run of automatic skipping, and the two watchers.
    private val liveTried = HashSet<Int>()
    private var liveJob: Job? = null
    private var npJob: Job? = null
    private var playerGaveTitle = false
    private const val LIVE_PATIENCE_MS = 15_000L
    private const val MAX_LIVE_TRIES = 40
    private const val NP_FIRST_DELAY_MS = 12_000L
    private const val NP_POLL_MS = 30_000L

    // Scan the dial: hops through the working stations, a few seconds each, until stopped.
    private var scanJob: Job? = null
    private const val SCAN_HOLD_MS = 10_000L
    private const val SCAN_CONNECT_MS = 16_000L

    var isPlaying by mutableStateOf(false)
        private set
    var hasMedia by mutableStateOf(false)
        private set
    var current by mutableStateOf<Episode?>(null)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var speed by mutableFloatStateOf(1f)
        private set
    var queueIndex by mutableIntStateOf(0)
        private set

    /** True while "Scan the dial" is hopping from station to station. */
    var scanning by mutableStateOf(false)
        private set

    /** What the live station says is on air now (its stream title), or "" when it doesn't say. */
    var nowPlaying by mutableStateOf("")
        private set

    /** Where the audio now playing comes from; follows a fail-over to the other website. */
    var source by mutableStateOf(AudioSource.NONE)
        private set
    val queue = mutableStateListOf<Episode>()

    /** True while a radio channel (rather than a normal queue) is playing. */
    var channelMode by mutableStateOf(false)
        private set
    var artFor: ((Episode) -> ByteArray?)? = null
    var defaultArt: ((Episode) -> Uri?)? = null
    var onChannelNeedsMore: (() -> Unit)? = null

    var sleepEndAt by mutableLongStateOf(0L)
    var sleepAtEnd by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)

    private var appCtx: Context? = null
    val ready: Boolean get() = controller != null

    private fun widget() {
        val ctx = appCtx ?: return
        val ep = current ?: return
        val onAir = ep.isLive && nowPlaying.isNotBlank()
        if (isPlaying) RadioWidget.remember(ctx, ep)
        RadioWidget.show(ctx, if (onAir) nowPlaying else ep.title, if (onAir) ep.title else ep.series, Pictures.of(ctx, ep, nowPlaying), ep.isLive, isPlaying)
    }

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            isPlaying = playing
            widget()
            if (!playing) controller?.let { saveProgress(it) }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            applyItem(mediaItem)
            // When Radio Was opens with two minutes of adverts: skip them unless resuming.
            controller?.let { if (startOf(current) > 0 && it.currentPosition < 1_000) it.seekTo(startOf(current)) }
            widget()
            controller?.let { refreshQueue(it) }
            controller?.let { c2 -> if (channelMode && c2.mediaItemCount - c2.currentMediaItemIndex < 6) onChannelNeedsMore?.invoke() }
            prefetchNext()
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && sleepAtEnd) {
                sleepAtEnd = false
                controller?.pause()
                message = "Sleep timer: paused at the end of the episode. Good night!"
            }
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            val item = controller?.currentMediaItem
            val id = item?.mediaId?.toIntOrNull()
            nowPlaying = if (id != null && id in LIVE_ID_MIN..LIVE_ID_MAX) {
                LiveParse.cleanNowPlaying(mediaMetadata.title?.toString(), item.mediaMetadata.title?.toString().orEmpty())
            } else {
                ""
            }
            widget()
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            controller?.let { refreshQueue(it) }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            speed = playbackParameters.speed
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY && current?.isLive == true) {
                liveTried.clear()
                liveJob?.cancel()
                current?.let { LiveStations.markResponding(it.url) }
            }
            if (playbackState == Player.STATE_ENDED) {
                current?.let { if (!it.isLive) Store.markFinished(it.id) }
                sleepAtEnd = false
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            current?.let { if (it.id > 0) Site.forgetMp3(it.id) }
            if (current?.isLive == true) {
                autoNextLive()
                return
            }
            if (tryNextSource()) return
            message = "Can't play this one right now (" + (error.cause?.message ?: error.errorCodeName) + ")"
        }
    }

    private val tried = HashMap<Int, Int>()
    private val bg = java.util.concurrent.Executors.newSingleThreadExecutor()

    /** Looks up the next episode's audio address ahead of time so it starts without a pause. */
    private fun prefetchNext() {
        val c = controller ?: return
        val i = c.currentMediaItemIndex + 1
        if (i >= c.mediaItemCount) return
        val uri = c.getMediaItemAt(i).localConfiguration?.uri ?: return
        if (uri.scheme != "re") return
        val id = uri.lastPathSegment?.toIntOrNull() ?: return
        bg.execute { try { Site.resolveMp3(id) } catch (e: Exception) { } }
    }

    /** If this episode is also available from another source, switch to it at the same position. */
    private fun tryNextSource(): Boolean {
        val c = controller ?: return false
        val ep = current ?: return false
        if (ep.alts.isEmpty()) return false
        val n = (tried[ep.id] ?: 0) + 1
        if (n > ep.alts.size) return false
        tried[ep.id] = n
        val idx = c.currentMediaItemIndex
        val pos = c.currentPosition
        val item = c.getMediaItemAt(idx).buildUpon().setUri(ep.alts[n - 1]).build()
        c.replaceMediaItem(idx, item)
        source = sourceOf(ep, item.localConfiguration?.uri)
        c.seekTo(idx, pos)
        c.prepare()
        c.play()
        return true
    }

    fun connect(ctx: Context) {
        appCtx = ctx.applicationContext
        if (controller != null || connecting) return
        connecting = true
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val future = MediaController.Builder(ctx, token).buildAsync()
        future.addListener({
            try {
                val c = future.get()
                controller = c
                c.addListener(listener)
                applyItem(c.currentMediaItem)
                refreshQueue(c)
                isPlaying = c.isPlaying
                speed = c.playbackParameters.speed
                widget()
                val hadPending = pending != null
                pending?.invoke()
                pending = null
                if (!hadPending && c.mediaItemCount == 0) restoreLast(c)
            } catch (e: Exception) {
                message = "Could not start the player: ${e.message}"
            }
            connecting = false
        }, ContextCompat.getMainExecutor(ctx))
        startLoop()
    }

    /** Puts the last episode back in the player (paused) so you can carry on where you left off. */
    private fun restoreLast(c: MediaController) {
        val ep = Store.history.firstOrNull { !it.isLive } ?: return
        val pos = Store.position(ep.id)
        if (pos < 30_000) return
        queueMap[ep.id] = ep
        c.setMediaItems(listOf(ep.toMediaItem()), 0, pos)
        applyItem(c.currentMediaItem)
    }

    private fun episodeOf(item: MediaItem): Episode {
        val id = item.mediaId.toIntOrNull() ?: 0
        return queueMap[id] ?: Episode(
            id,
            item.mediaMetadata.title?.toString().orEmpty(),
            item.mediaMetadata.artist?.toString().orEmpty()
        )
    }

    /** Works out the source from the address being played (a website episode, an Archive file or a live station). */
    private fun sourceOf(ep: Episode?, uri: Uri?): AudioSource {
        if (ep != null && ep.isLive) return AudioSource.LIVE
        if (uri == null) return AudioSource.NONE
        val host = uri.host.orEmpty().lowercase()
        return when {
            uri.scheme == "re" -> AudioSource.RADIOECHOES
            host == "archive.org" || host.endsWith(".archive.org") -> AudioSource.ARCHIVE
            host == "radioechoes.com" || host.endsWith(".radioechoes.com") -> AudioSource.RADIOECHOES
            host == "otrcat.com" || host.endsWith(".otrcat.com") -> AudioSource.OTRCAT
            else -> AudioSource.NONE
        }
    }

    private fun applyItem(item: MediaItem?) {
        nowPlaying = ""
        if (item == null) {
            hasMedia = false
            current = null
            source = AudioSource.NONE
            return
        }
        if (item.mediaId.toIntOrNull() == null) return
        val ep = episodeOf(item)
        current = ep
        hasMedia = true
        source = sourceOf(ep, item.localConfiguration?.uri)
        Store.addHistory(ep)
    }

    private fun refreshQueue(c: MediaController) {
        val list = ArrayList<Episode>()
        for (i in 0 until c.mediaItemCount) list.add(episodeOf(c.getMediaItemAt(i)))
        queue.clear()
        queue.addAll(list)
        queueIndex = c.currentMediaItemIndex
    }

    private fun Episode.toMediaItem(): MediaItem {
        val md = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(series.ifBlank { "Radio One" })
            .setAlbumTitle(date)
        val pic = Art.artOf(this)
        if (pic.isNotBlank()) {
            md.setArtworkUri(BwArt.uriFor(pic))
        } else {
            val bytes = artFor?.invoke(this)
            if (bytes != null) md.setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            else defaultArt?.invoke(this)?.let { md.setArtworkUri(it) }
        }
        // An episode with its own web address that was downloaded plays from the file, so it works offline.
        val local = if (url.isNotBlank()) Store.localFile(id) else null
        val b = MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(if (local != null) Uri.fromFile(local).toString() else if (url.isNotBlank()) url else "re://episode/$id")
            .setMediaMetadata(md.build())
        // Episodes from the websites are MP3 files; a live station's or a podcast's format is left for the player to work out.
        val podcast = id <= PODCAST_ID_BASE && id > PODCAST_ID_BASE - 0x4000000
        if (!isLive && !podcast) b.setMimeType(MimeTypes.AUDIO_MPEG)
        return b.build()
    }

    /** Plays [list] starting at [startIndex]; tapping the episode that is already playing pauses/resumes it. */
    fun play(list: List<Episode>, startIndex: Int, startMs: Long? = null) {
        list.getOrNull(startIndex)?.let { if (it.isLive) { playLive(it); return } }
        val c = controller
        if (c == null) {
            pending = { play(list, startIndex, startMs) }
            return
        }
        val first = list.getOrNull(startIndex) ?: return
        if (startMs == null && current?.id == first.id && hasMedia) {
            toggle()
            return
        }
        channelMode = false
        artFor = null
        tried.clear()
        openPlayerIfWanted()
        val window = list.drop(startIndex).take(100)
        window.forEach { queueMap[it.id] = it }
        c.setMediaItems(window.map { it.toMediaItem() }, 0, startMs ?: Store.position(first.id))
        c.prepare()
        c.play()
    }

    /**
     * Scan the dial: plays each working station for about ten seconds (counted from when it starts to play),
     * then moves to the next one, starting after the station now playing. Stops when the user taps a station,
     * Pause, Previous/Next or Stop, or starts something that is not a live station.
     */
    fun startScan() {
        if (controller == null) {
            pending = { startScan() }
            return
        }
        if (!LiveStations.online()) {
            message = "There is no internet connection."
            return
        }
        val from = current?.takeIf { it.isLive }?.id
        val first = LiveParse.nextStation(LiveStations.all, from, 1) ?: return
        scanJob?.cancel()
        scanning = true
        liveTried.clear()
        startLive(first.toEpisode())
        scanJob = scope.launch {
            while (isActive && scanning) {
                // Give the player a moment to drop the previous station before looking at "is playing".
                delay(1_500)
                var waited = 0L
                while (isActive && scanning && !isPlaying && waited < SCAN_CONNECT_MS) {
                    delay(500)
                    waited += 500
                }
                if (!scanning) break
                delay(SCAN_HOLD_MS)
                if (!scanning) break
                val cur = current
                if (cur == null || !cur.isLive) break
                val next = LiveParse.nextStation(LiveStations.all, cur.id, 1) ?: break
                liveTried.clear()
                startLive(next.toEpisode())
            }
            scanning = false
        }
    }

    fun stopScan() {
        scanning = false
        scanJob?.cancel()
        scanJob = null
    }

    /** The user picked a live station; tapping the one that is already playing pauses/resumes it. */
    fun playLive(ep: Episode) {
        stopScan()
        Store.noteStation(ep.url)
        val c = controller
        if (c == null) {
            pending = { playLive(ep) }
            return
        }
        if (current?.id == ep.id && hasMedia) {
            toggle()
            return
        }
        liveTried.clear()
        openPlayerIfWanted()
        startLive(ep)
    }

    /** When started by a tap on something to play, Now Playing opens at once (unless switched off in Settings). */
    private fun openPlayerIfWanted() {
        Nav.showPlayer = true
    }

    /** Moves to the next (+1) or previous (-1) live station that responds. */
    fun nextLive(step: Int) {
        stopScan()
        val st = LiveParse.nextStation(LiveStations.all, current?.id, step) ?: return
        liveTried.clear()
        startLive(st.toEpisode())
    }

    private fun startLive(ep: Episode) {
        val c = controller ?: return
        channelMode = false
        artFor = null
        tried.clear()
        queueMap[ep.id] = ep
        playerGaveTitle = false
        nowPlaying = ""
        c.setPlaybackParameters(PlaybackParameters(1f))
        c.setMediaItem(ep.toMediaItem())
        c.prepare()
        c.play()
        LiveStations.remember(ep.url)
        watchLive(ep)
        watchNowPlaying(ep)
    }

    /** A station that does not answer, or is still not playing after a while, is skipped: on to the next one that responds. */
    private fun autoNextLive() {
        val cur = current ?: return
        if (!cur.isLive) return
        liveTried.add(cur.id)
        if (!LiveStations.online()) {
            message = "There is no internet connection."
            liveTried.clear()
            return
        }
        // The very next station in the list, grey or not, until one plays.
        val next = LiveParse.nextInList(LiveStations.all, cur.id, liveTried)
        if (next == null || liveTried.size >= MAX_LIVE_TRIES) {
            message = "No live station is responding right now. Try again in a little while."
            liveTried.clear()
            return
        }
        message = "${cur.title} isn't responding. Trying ${next.title}…"
        startLive(next.toEpisode())
    }

    private fun watchLive(ep: Episode) {
        liveJob?.cancel()
        liveJob = scope.launch {
            delay(LIVE_PATIENCE_MS)
            val c = controller ?: return@launch
            if (current?.id == ep.id && c.playWhenReady && c.playbackState != Player.STATE_READY) autoNextLive()
        }
    }

    /** The player reported a stream title for the station now playing. */
    fun onStreamTitle(raw: String?) {
        val ep = current ?: return
        if (!ep.isLive) return
        val clean = LiveParse.cleanNowPlaying(raw, ep.title)
        if (clean.isNotEmpty()) {
            nowPlaying = clean
            playerGaveTitle = true
            widget()
        }
    }

    /** If the player itself never reports a title, ask the station directly every half minute. */
    private fun watchNowPlaying(ep: Episode) {
        npJob?.cancel()
        if (ep.url.lowercase().contains(".m3u8")) return
        npJob = scope.launch {
            delay(NP_FIRST_DELAY_MS)
            while (isActive && current?.id == ep.id) {
                if (isPlaying && !playerGaveTitle) {
                    val raw = withContext(Dispatchers.IO) {
                        try {
                            NowPlayingSniffer.title(ep.url)
                        } catch (e: Exception) {
                            ""
                        }
                    }
                    val clean = LiveParse.cleanNowPlaying(raw, ep.title)
                    if (clean.isNotEmpty() && current?.id == ep.id) { nowPlaying = clean; widget() }
                }
                delay(NP_POLL_MS)
            }
        }
    }

    /** Starts a radio channel: [list] from the first item, joined [offsetMs] into it, without saving resume points. */
    fun playChannel(list: List<Episode>, offsetMs: Long) {
        val c = controller
        if (c == null) {
            pending = { playChannel(list, offsetMs) }
            return
        }
        channelMode = true
        list.forEach { queueMap[it.id] = it }
        c.setMediaItems(list.map { it.toMediaItem() }, 0, offsetMs)
        c.prepare()
        c.play()
    }

    fun appendChannel(list: List<Episode>) {
        val c = controller ?: return
        list.forEach { queueMap[it.id] = it }
        c.addMediaItems(list.map { it.toMediaItem() })
    }

    fun pause() { controller?.pause() }

    fun toggle() {
        val c = controller ?: return
        stopScan()
        if (c.isPlaying) {
            c.pause()
        } else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        }
    }

    private fun startOf(ep: Episode?): Long = if (ep != null && WrwCore.isWrw(ep.url)) 120_000L else 0L

    fun restart() { seekTo(startOf(current)) }

    fun seekTo(ms: Long) { controller?.seekTo(ms.coerceAtLeast(0)) }

    fun skip(deltaMs: Long) {
        val c = controller ?: return
        c.seekTo((c.currentPosition + deltaMs).coerceAtLeast(0))
    }

    fun next() { controller?.seekToNextMediaItem() }

    fun previous() {
        val c = controller ?: return
        if (c.currentPosition > 5_000 || !c.hasPreviousMediaItem()) c.seekTo(startOf(current)) else c.seekToPreviousMediaItem()
    }

    fun changeSpeed(s: Float) { controller?.setPlaybackParameters(PlaybackParameters(s)) }

    // ---------- queue ----------

    fun addToQueue(ep: Episode, playNext: Boolean) {
        val c = controller
        if (c == null || c.mediaItemCount == 0) {
            play(listOf(ep), 0)
            return
        }
        queueMap[ep.id] = ep
        val item = ep.toMediaItem()
        if (playNext) c.addMediaItem(c.currentMediaItemIndex + 1, item) else c.addMediaItem(item)
        message = if (playNext) "Will play next" else "Added to the queue"
    }

    fun jumpTo(index: Int) {
        val c = controller ?: return
        c.seekTo(index, 0L)
        if (c.playbackState == Player.STATE_IDLE) c.prepare()
        c.play()
    }

    fun removeFromQueue(index: Int) {
        val c = controller ?: return
        if (index in 0 until c.mediaItemCount) c.removeMediaItem(index)
    }

    fun moveInQueue(from: Int, to: Int) {
        val c = controller ?: return
        if (from in 0 until c.mediaItemCount && to in 0 until c.mediaItemCount) c.moveMediaItem(from, to)
    }

    fun clearUpcoming() {
        val c = controller ?: return
        val from = c.currentMediaItemIndex + 1
        if (from < c.mediaItemCount) c.removeMediaItems(from, c.mediaItemCount)
    }

    // ---------- sleep timer ----------

    fun setSleep(minutes: Int) {
        sleepAtEnd = false
        sleepEndAt = if (minutes <= 0) 0L else System.currentTimeMillis() + minutes * 60_000L
    }

    fun setSleepAtEnd() {
        sleepEndAt = 0L
        sleepAtEnd = true
    }

    fun stop() {
        stopScan()
        controller?.let {
            saveProgress(it)
            it.stop()
            it.clearMediaItems()
        }
        hasMedia = false
        current = null
        source = AudioSource.NONE
        nowPlaying = ""
        liveJob?.cancel()
        npJob?.cancel()
        isPlaying = false
        sleepAtEnd = false
        channelMode = false
    }

    private fun saveProgress(c: MediaController) {
        if (channelMode) return
        val ep = current ?: return
        if (ep.isLive) return
        Store.savePosition(ep.id, c.currentPosition, c.duration.let { if (it == C.TIME_UNSET) 0L else it })
    }

    private fun startLoop() {
        scope.launch {
            var tick = 0
            var faded = false
            while (true) {
                delay(500)
                val c = controller
                if (c != null) {
                    positionMs = c.currentPosition.coerceAtLeast(0)
                    val d = c.duration
                    durationMs = if (d == C.TIME_UNSET || d < 0) 0L else d
                    tick++
                    if (isPlaying && tick % 10 == 0) saveProgress(c)
                    val ep = current
                    val app = appCtx
                    if (isPlaying && ep != null && app != null && tick % 20 == 0) {
                        val show = if (ep.isLive) ShowName.showOf(nowPlaying).ifBlank { ep.title } else ep.series.ifBlank { ep.title }
                        ListenStats.add(app, show, 10)
                        if (!ep.isLive && durationMs > 0 && positionMs >= durationMs * 95 / 100) ListenStats.finished(app, ep.id)
                    }
                }
                if (sleepEndAt > 0) {
                    val remaining = sleepEndAt - System.currentTimeMillis()
                    if (remaining <= 0) {
                        sleepEndAt = 0L
                        c?.pause()
                        c?.volume = 1f
                        faded = false
                        message = "Sleep timer: playback paused. Good night!"
                    } else if (remaining < SleepCore.FADE_MS) {
                        c?.volume = SleepCore.fadeVolume(remaining)
                        faded = true
                    }
                } else if (faded) {
                    // The timer was cancelled or changed during the fade: back to full volume.
                    c?.volume = 1f
                    faded = false
                }
            }
        }
    }
}
