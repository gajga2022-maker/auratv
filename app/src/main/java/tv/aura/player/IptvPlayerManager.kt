package tv.aura.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import okhttp3.OkHttpClient

enum class AspectMode(val label: String, val resize: Int) {
    FIT("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    ZOOM("Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    STRETCH("Stretch", AspectRatioFrameLayout.RESIZE_MODE_FILL),
}

data class Telemetry(
    val state: String = "IDLE",
    val resolution: String = "-",
    val fps: Float = 0f,
    val codec: String = "-",
    val videoKbps: Int = 0,
    val bandwidthKbps: Long = 0,
    val dropped: Int = 0,
    val bufferMs: Long = 0,
)

@OptIn(UnstableApi::class)
class IptvPlayerManager(context: Context) {
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private var retries = 0
    private var currentUrl: String? = null
    private var droppedTotal = 0
    private var bandwidth = 0L
    private var subsOn = false

    val player: ExoPlayer

    private val _telemetry = MutableStateFlow(Telemetry())
    val telemetry: StateFlow<Telemetry> = _telemetry.asStateFlow()

    private val _aspect = MutableStateFlow(AspectMode.FIT)
    val aspect: StateFlow<AspectMode> = _aspect.asStateFlow()

    init {
        val http = OkHttpClient.Builder().retryOnConnectionFailure(true).build()
        val ds = OkHttpDataSource.Factory(http).setUserAgent("AuraTV/1.0")
        val load = DefaultLoadControl.Builder()
            .setBufferDurationsMs(2_000, 15_000, 500, 1_000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        player = ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(ds))
            .setLoadControl(load)
            .build()
        player.playWhenReady = true
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()

        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) retries = 0
            }
            override fun onPlayerError(error: PlaybackException) {
                val url = currentUrl ?: return
                if (retries < 3) {
                    retries++
                    scope.launch {
                        delay(1_000L * retries)
                        player.setMediaItem(MediaItem.fromUri(url))
                        player.prepare()
                    }
                }
            }
        })
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onDroppedVideoFrames(e: AnalyticsListener.EventTime, n: Int, ms: Long) { droppedTotal += n }
            override fun onBandwidthEstimate(e: AnalyticsListener.EventTime, t: Int, b: Long, bitrate: Long) {
                bandwidth = bitrate
            }
        })
        scope.launch {
            while (isActive) { publish(); delay(1_000) }
        }
    }

    private fun publish() {
        val f = player.videoFormat
        val codec = when {
            f?.sampleMimeType?.contains("hevc") == true -> "HEVC"
            f?.sampleMimeType?.contains("avc") == true -> "H.264"
            f?.sampleMimeType?.contains("av01") == true -> "AV1"
            f?.sampleMimeType?.contains("vp9") == true -> "VP9"
            else -> "-"
        }
        _telemetry.value = Telemetry(
            state = when (player.playbackState) {
                Player.STATE_BUFFERING -> "BUFFERING"
                Player.STATE_READY -> "READY"
                Player.STATE_ENDED -> "ENDED"
                else -> "IDLE"
            },
            resolution = if (f != null && f.width > 0) "${f.width}x${f.height}" else "-",
            fps = f?.frameRate?.takeIf { it > 0 } ?: 0f,
            codec = codec,
            videoKbps = ((f?.bitrate ?: 0).coerceAtLeast(0)) / 1000,
            bandwidthKbps = bandwidth / 1000,
            dropped = droppedTotal,
            bufferMs = player.totalBufferedDuration,
        )
    }

    fun play(url: String) {
        if (url == currentUrl && player.playbackState != Player.STATE_IDLE) return
        currentUrl = url; retries = 0
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
    }

    fun cycleAspect() {
        _aspect.value = AspectMode.values()[(_aspect.value.ordinal + 1) % AspectMode.values().size]
    }

    fun cycleAudio() {
        val groups = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO && it.isSupported }
        if (groups.size < 2) return
        val cur = groups.indexOfFirst { it.isSelected }.coerceAtLeast(0)
        val next = groups[(cur + 1) % groups.size]
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(next.mediaTrackGroup, 0)).build()
    }

    fun toggleSubtitles(): Boolean {
        subsOn = !subsOn
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subsOn).build()
        return subsOn
    }

    fun release() { scope.cancel(); player.release() }
}
