package com.vknxworks.redctrl.ui.media

import android.content.Context
import android.view.TextureView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.vknxworks.redctrl.data.reddit.Video
import java.io.File
import java.time.LocalTime

/**
 * Reddit videos (v.redd.it HLS with sound, GIFs as mp4) through AndroidX Media3, as JellyCtrl plays its streams.
 * One video plays at a time: starting one stops any other, like RedCtrl for Linux. Nothing starts by itself;
 * videos start muted when "Start videos muted" is on, loop when "Loop videos" is on, and stay at about 480p
 * while saving data.
 */
@androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
class PlayerHub(private val context: Context) {
    var activeId by mutableStateOf<String?>(null)
        private set
    var playing by mutableStateOf(false)
        private set
    var buffering by mutableStateOf(false)
        private set
    var muted by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
        private set
    var aspect by mutableFloatStateOf(0f)
        private set

    /** User-Agent for the video requests (Reddit's rules). */
    var userAgent: () -> String = { "android:com.vknxworks.redctrl" }

    /** "Save playback diagnostics": technical facts only (codecs, decoders, errors), no titles or addresses. */
    var diagnostics = false
    val logFile = File(context.filesDir, "playback.log")

    private var player: ExoPlayer? = null
    private var surface: TextureView? = null

    private fun log(line: String) {
        if (!diagnostics) return
        runCatching {
            if (logFile.length() > 64 * 1024) {
                val keep = logFile.readText().takeLast(32 * 1024)
                logFile.writeText(keep)
            }
            logFile.appendText("${LocalTime.now().withNano(0)} $line\n")
        }
    }

    fun clearLog() {
        logFile.delete()
    }

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            playing = isPlaying
        }

        override fun onPlaybackStateChanged(state: Int) {
            buffering = state == Player.STATE_BUFFERING
            player?.let { p -> if (p.duration != C.TIME_UNSET) duration = p.duration }
            if (state == Player.STATE_ENDED) log("ended")
        }

        override fun onPlayerError(e: PlaybackException) {
            error = e.errorCodeName
            log("error ${e.errorCodeName}")
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) aspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
        }
    }

    private val analytics = object : AnalyticsListener {
        override fun onVideoDecoderInitialized(eventTime: AnalyticsListener.EventTime, decoderName: String, initializedTimestampMs: Long, initializationDurationMs: Long) {
            log("video decoder $decoderName (${initializationDurationMs} ms)")
        }

        override fun onAudioDecoderInitialized(eventTime: AnalyticsListener.EventTime, decoderName: String, initializedTimestampMs: Long, initializationDurationMs: Long) {
            log("audio decoder $decoderName")
        }

        override fun onVideoInputFormatChanged(eventTime: AnalyticsListener.EventTime, format: Format, decoderReuseEvaluation: DecoderReuseEvaluation?) {
            log("video ${format.sampleMimeType} ${format.width}x${format.height} ${format.bitrate / 1000} kb/s")
        }

        override fun onDroppedVideoFrames(eventTime: AnalyticsListener.EventTime, droppedFrames: Int, elapsedMs: Long) {
            log("dropped $droppedFrames frames")
        }
    }

    private fun ensure(): ExoPlayer = player ?: ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultHttpDataSource.Factory().setUserAgent(userAgent()).setAllowCrossProtocolRedirects(false)))
        .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
        .setHandleAudioBecomingNoisy(true)
        .setUsePlatformDiagnostics(false)
        .build().also {
            it.addListener(listener)
            it.addAnalyticsListener(analytics)
            player = it
        }

    /** Starts [video] for the view [id] (stops any other). */
    fun play(id: String, video: Video, startMuted: Boolean, loop: Boolean, savingData: Boolean, startAt: Long = 0) {
        val p = ensure()
        val url = video.playUrl
        if (url.isEmpty()) return
        activeId = id
        error = null
        aspect = if (video.width > 0 && video.height > 0) video.width.toFloat() / video.height else 0f
        duration = video.duration * 1000
        position = startAt
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().apply {
            if (savingData) setMaxVideoSize(854, 480).setMaxVideoBitrate(1_200_000) else clearVideoSizeConstraints().setMaxVideoBitrate(Int.MAX_VALUE)
        }.build()
        val item = MediaItem.Builder().setUri(url).apply { if (url.contains(".m3u8")) setMimeType(MimeTypes.APPLICATION_M3U8) }.build()
        p.setMediaItem(item, startAt)
        p.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        muted = startMuted
        p.volume = if (startMuted) 0f else 1f
        p.prepare()
        p.playWhenReady = true
        log("start ${if (url.contains(".m3u8")) "hls" else "mp4"}${if (savingData) ", saving data" else ""}")
    }

    /** The view showing the active video draws into [view]. */
    fun attach(id: String, view: TextureView) {
        if (activeId != id) return
        surface = view
        player?.setVideoTextureView(view)
    }

    fun detach(view: TextureView) {
        if (surface === view) {
            player?.clearVideoTextureView(view)
            surface = null
        }
    }

    /** Moves the active video to another view (full screen and back), keeping its place. */
    fun handOver(fromId: String, toId: String) {
        if (activeId == fromId) activeId = toId
    }

    fun toggle() {
        val p = player ?: return
        if (p.playbackState == Player.STATE_ENDED) p.seekTo(0)
        p.playWhenReady = !p.playWhenReady
    }

    fun toggleMute() {
        val p = player ?: return
        muted = !muted
        p.volume = if (muted) 0f else 1f
    }

    fun seek(ms: Long) {
        player?.seekTo(ms.coerceAtLeast(0))
        position = ms
    }

    /** Reads the position (the views call this while showing). */
    fun tick() {
        val p = player ?: return
        position = p.currentPosition
        if (p.duration != C.TIME_UNSET) duration = p.duration
    }

    fun pauseAll() {
        player?.playWhenReady = false
    }

    /** Stops whatever plays if [id] is the active one (its view went away). */
    fun stop(id: String) {
        if (activeId == id) stopAll()
    }

    fun stopAll() {
        player?.let {
            it.removeListener(listener)
            it.removeAnalyticsListener(analytics)
            it.release()
        }
        player = null
        surface = null
        activeId = null
        playing = false
        buffering = false
    }
}
