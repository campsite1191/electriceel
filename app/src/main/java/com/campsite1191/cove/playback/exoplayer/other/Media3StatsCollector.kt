package com.campsite1191.cove.playback.exoplayer.other

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlaybackStatsListener
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import com.campsite1191.cove.media.sabr.GoogleVideoHosts
import com.campsite1191.cove.playback.autoframerate.AutoFrameRateHelper
import com.campsite1191.cove.playback.exoplayer.PlayerMediaSourceFactory
import com.campsite1191.cove.playback.exoplayer.renderer.DebugInfoMediaCodecVideoRenderer
import com.campsite1191.cove.playback.exoplayer.ExoUtils
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Immutable
data class PlaybackStatsSnapshot(
    val visible: Boolean = false,
    val videoSummary: String = "",
    val decoderSummary: String = "",
    val audioSummary: String = "",
    val displaySummary: String = "",
    val networkSummary: String = "",
    val bufferSummary: String = ""
)

internal fun formatHdrTransfer(colorTransfer: Int): String = when (colorTransfer) {
    C.COLOR_TRANSFER_ST2084 -> "HDR10/PQ"
    C.COLOR_TRANSFER_HLG -> "HLG"
    C.COLOR_TRANSFER_SDR -> "SDR"
    else -> "SDR"
}

internal fun formatBitrate(bps: Long): String {
    if (bps <= 0L) return "—"
    return if (bps >= 1_000_000L) {
        val mbps = (bps / 100_000.0).roundToInt() / 10.0
        "$mbps Mbps"
    } else {
        "${bps / 1_000} kbps"
    }
}

internal fun formatVideoStats(format: Format?): String {
    if (format == null) return "Video: —"
    val res = if (format.width > 0 && format.height > 0) "${format.width}×${format.height}" else "—"
    val fps = if (format.frameRate > 0f) "@${format.frameRate.roundToInt()}" else ""
    val codec = format.codecs ?: format.sampleMimeType ?: "—"
    val hdr = formatHdrTransfer(format.colorInfo?.colorTransfer ?: Format.NO_VALUE)
    val bitrate = formatBitrate(format.bitrate.toLong())
    val itag = format.id?.let { " [$it]" } ?: ""
    return "Video: $res$fps • $codec • $hdr • $bitrate$itag"
}

internal fun formatDecoderStats(
    decoderName: String?,
    renderedFps: Float,
    droppedFrames: Int,
    tunneled: Boolean
): String {
    val name = decoderName ?: "—"
    val fpsText = if (tunneled) "Tunneled" else "${renderedFps.roundToInt()} fps"
    return "Decoder: $name • $fpsText • Dropped: $droppedFrames"
}

/**
 * On-demand Media3 stats collector. Attaches [AnalyticsListener] and [PlaybackStatsListener]
 * to [ExoPlayer] ONLY while [setEnabled] is true, and samples at 1 Hz.
 */
class Media3StatsCollector(
    private val context: Context,
    private val protocolProvider: () -> String,
    private val videoRendererProvider: () -> DebugInfoMediaCodecVideoRenderer?,
    private val afrHelperProvider: () -> AutoFrameRateHelper?
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableSnapshot = MutableStateFlow(PlaybackStatsSnapshot())
    val snapshot: StateFlow<PlaybackStatsSnapshot> = mutableSnapshot.asStateFlow()

    private var player: ExoPlayer? = null
    private var enabled = false
    private var attached = false
    private var samplerJob: Job? = null

    private var videoDecoderName: String? = null
    private var audioDecoderName: String? = null
    private var lastCdnHost: String? = null
    private var lastThroughputBps: Long = 0L
    private var lastRenderedCount: Int = 0
    private var lastSampleElapsedMs: Long = 0L

    private val playbackStatsListener = PlaybackStatsListener(false, null)
    private val analyticsListener = object : AnalyticsListener {
        override fun onVideoDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long
        ) {
            videoDecoderName = decoderName
        }

        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long
        ) {
            audioDecoderName = decoderName
        }

        override fun onLoadCompleted(
            eventTime: AnalyticsListener.EventTime,
            loadEventInfo: androidx.media3.exoplayer.source.LoadEventInfo,
            mediaLoadData: androidx.media3.exoplayer.source.MediaLoadData
        ) {
            loadEventInfo.uri.host?.let { lastCdnHost = it }
            if (loadEventInfo.loadDurationMs > 0 && loadEventInfo.bytesLoaded > 0) {
                lastThroughputBps = (loadEventInfo.bytesLoaded * 8_000L) / loadEventInfo.loadDurationMs
            }
        }
    }

    val isHudEnabled: Boolean get() = enabled

    fun updateEnabled(enable: Boolean) {
        if (enabled == enable) return
        enabled = enable
        if (enable) {
            attachListenersIfNeeded()
            startSampling()
        } else {
            stopSampling()
            detachListeners()
            mutableSnapshot.value = PlaybackStatsSnapshot(visible = false)
        }
    }

    fun onPlayerCreated(newPlayer: ExoPlayer) {
        if (player === newPlayer) return
        detachListeners()
        player = newPlayer
        resetSessionCounters()
        if (enabled) {
            attachListenersIfNeeded()
            startSampling()
        }
    }

    fun onPlayerReleased() {
        stopSampling()
        detachListeners()
        player = null
        resetSessionCounters()
        if (enabled) {
            mutableSnapshot.value = PlaybackStatsSnapshot(visible = true)
        }
    }

    private fun resetSessionCounters() {
        videoDecoderName = null
        audioDecoderName = null
        lastCdnHost = null
        lastThroughputBps = 0L
        lastRenderedCount = 0
        lastSampleElapsedMs = 0L
    }

    private fun attachListenersIfNeeded() {
        val current = player ?: return
        if (attached) return
        current.addAnalyticsListener(analyticsListener)
        current.addAnalyticsListener(playbackStatsListener)
        attached = true
    }

    private fun detachListeners() {
        val current = player
        if (current != null && attached) {
            current.removeAnalyticsListener(analyticsListener)
            current.removeAnalyticsListener(playbackStatsListener)
        }
        attached = false
    }

    private fun startSampling() {
        if (samplerJob?.isActive == true) return
        samplerJob = scope.launch {
            while (isActive && enabled) {
                sampleNow()
                delay(1_000L)
            }
        }
    }

    private fun stopSampling() {
        samplerJob?.cancel()
        samplerJob = null
    }

    private fun sampleNow() {
        val p = player
        if (p == null) {
            mutableSnapshot.value = PlaybackStatsSnapshot(visible = enabled)
            return
        }

        val renderer = videoRendererProvider()
        val counters = p.videoDecoderCounters
        counters?.ensureUpdated()
        val nowMs = SystemClock.elapsedRealtime()
        val renderedTotal = counters?.renderedOutputBufferCount ?: 0
        val dtMs = if (lastSampleElapsedMs > 0L) (nowMs - lastSampleElapsedMs).coerceAtLeast(1L) else 0L
        val renderedFps = if (dtMs > 0L && renderedTotal >= lastRenderedCount) {
            ((renderedTotal - lastRenderedCount) * 1_000f) / dtMs
        } else {
            0f
        }
        lastRenderedCount = renderedTotal
        lastSampleElapsedMs = nowMs

        val tunneled = renderer != null && renderer.isTunneling() && !renderer.isRenderedCountKnown()
        val dropped = counters?.droppedBufferCount ?: 0

        val audio = p.audioFormat
        val audioSummary = if (audio == null) {
            "Audio: —"
        } else {
            val ch = if (audio.channelCount > 0) "${audio.channelCount}ch" else "—"
            val sr = if (audio.sampleRate > 0) "${audio.sampleRate / 1000} kHz" else "—"
            val lang = audio.language ?: "und"
            "Audio: ${audio.codecs ?: audio.sampleMimeType ?: "—"} • $ch $sr • $lang • ${audioDecoderName ?: "—"}"
        }

        val mode = afrHelperProvider()?.currentModeValue
        val displayMode = if (mode != null) "${mode.physicalWidth}×${mode.physicalHeight}@${mode.refreshRate.roundToInt()}Hz" else "—"
        val surfaceFps = renderer?.surfaceFrameRate?.takeIf { it > 0f }?.let { "${it.roundToInt()}Hz" } ?: "—"
        val displaySummary = "Display: $displayMode • Surface: $surfaceFps"

        val bwEstimate = DefaultBandwidthMeter.getSingletonInstance(context).bitrateEstimate
        val engine = "Media3"
        val protocol = protocolProvider().ifEmpty { "—" }
        val host = lastCdnHost ?: "—"
        val net = GoogleVideoHosts.getNetwork(host) ?: "—"
        val networkSummary = "Net: $engine/$protocol • $net ($host) • Est: ${formatBitrate(bwEstimate)} • Last: ${formatBitrate(lastThroughputBps)}"

        val totalBufSec = ((p.bufferedPosition - p.currentPosition).coerceAtLeast(0L) / 100.0).roundToInt() / 10.0
        val rawAheadUs = renderer?.bufferedAheadUs ?: C.TIME_UNSET
        val videoBufText = when {
            rawAheadUs == C.TIME_END_OF_SOURCE -> "EOS"
            rawAheadUs == C.TIME_UNSET || rawAheadUs < 0L -> "—"
            else -> "${(rawAheadUs / 100_000.0).roundToInt() / 10.0}s"
        }
        val stats = playbackStatsListener.playbackStats
        val rebuffers = stats?.totalRebufferCount ?: 0
        val bufferSummary = "Buffer: ${totalBufSec}s (Video $videoBufText) • Rebuffers: $rebuffers"

        val resolvedDecoder = videoDecoderName ?: ExoUtils.videoDecoderName
        mutableSnapshot.value = PlaybackStatsSnapshot(
            visible = enabled,
            videoSummary = formatVideoStats(p.videoFormat),
            decoderSummary = formatDecoderStats(resolvedDecoder, renderedFps, dropped, tunneled),
            audioSummary = audioSummary,
            displaySummary = displaySummary,
            networkSummary = networkSummary,
            bufferSummary = bufferSummary
        )
    }
}
