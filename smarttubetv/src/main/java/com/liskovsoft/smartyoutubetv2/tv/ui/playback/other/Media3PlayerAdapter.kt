package com.liskovsoft.smartyoutubetv2.tv.ui.playback.other

import androidx.leanback.media.PlayerAdapter
import androidx.media3.common.C
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.ScrubbingMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Leanback's PlayerAdapter over Media3's Player: its callbacks come from the player's events
 * (see Player.Listener), and only the continuous position is ticked, while playing and while
 * progress updates are enabled. Replaces Media3's LeanbackPlayerAdapter, which polls every
 * UPDATE_DELAY_MS for the whole playback.
 */
class Media3PlayerAdapter @JvmOverloads constructor(
    val player: Player,
    private val tickMs: Long = 100,
) : PlayerAdapter() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var ticker: Job? = null
    private var progressUpdatingEnabled = false
    private var lastPlaybackState = Player.STATE_IDLE
    private var lastDurationMs = C.TIME_UNSET
    private var lastMetadata: MediaMetadata? = null
    private var lastVideoSize = VideoSize.UNKNOWN
    private var lastPrepared = false

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val callback = callback ?: return
            val adapter = this@Media3PlayerAdapter

            callback.onPlayStateChanged(adapter)
            callback.onBufferingStateChanged(adapter, player.playbackState == Player.STATE_BUFFERING)
            callback.onCurrentPositionChanged(adapter)
            callback.onBufferedPositionChanged(adapter)

            val durationMs = player.duration
            if (durationMs != lastDurationMs) {
                lastDurationMs = durationMs
                callback.onDurationChanged(adapter)
            }

            val videoSize = player.videoSize
            if (videoSize != lastVideoSize) {
                lastVideoSize = videoSize
                callback.onVideoSizeChanged(adapter, videoSize.width, videoSize.height)
            }

            val metadata = player.mediaMetadata
            if (metadata != lastMetadata) {
                lastMetadata = metadata
                callback.onMetadataChanged(adapter)
            }

            val prepared = isPrepared()
            if (prepared != lastPrepared) {
                lastPrepared = prepared
                callback.onPreparedStateChanged(adapter)
            }

            val playbackState = player.playbackState
            if (playbackState == Player.STATE_ENDED && lastPlaybackState != Player.STATE_ENDED) {
                callback.onPlayCompleted(adapter)
            }
            lastPlaybackState = playbackState

            restartTicker()
        }

        override fun onPlayerError(error: PlaybackException) {
            callback?.onError(this@Media3PlayerAdapter, error.errorCode, error.message ?: "")
        }
    }

    init {
        player.addListener(listener)
    }

    override fun play() {
        player.play()
    }

    override fun pause() {
        player.pause()
    }

    override fun seekTo(positionInMs: Long) {
        player.seekTo(positionInMs)
    }

    override fun isPlaying(): Boolean = player.isPlaying

    override fun getDuration(): Long = player.duration

    override fun getCurrentPosition(): Long = player.currentPosition

    override fun getBufferedPosition(): Long = player.bufferedPosition

    override fun isPrepared(): Boolean =
        player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_ENDED

    override fun setProgressUpdatingEnabled(enable: Boolean) {
        progressUpdatingEnabled = enable
        restartTicker()
    }

    /**
     * Media3's scrubbing mode, for the seek gesture (see PlaybackTransportControlGlue): the
     * decoder steps through seeks faster, and not for a live stream, which has no stepping.
     */
    fun setScrubbingEnabled(enabled: Boolean) {
        if (enabled && player.isCurrentMediaItemLive) {
            return
        }

        ScrubbingMode.setEnabled(player, enabled)
    }

    fun release() {
        player.removeListener(listener)
        scope.cancel()
    }

    private fun restartTicker() {
        if (!progressUpdatingEnabled || !player.isPlaying) {
            ticker?.cancel()
            ticker = null
            return
        }

        if (ticker?.isActive == true) {
            return
        }

        ticker = scope.launch {
            while (isActive) {
                delay(tickMs)
                callback?.onCurrentPositionChanged(this@Media3PlayerAdapter)
            }
        }
    }
}
