package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import androidx.media3.common.C
import androidx.media3.common.Player

/**
 * Immutable snapshot of what the playback controls show, taken from the player.
 */
data class PlaybackState(
    val playbackState: Int = Player.STATE_IDLE,
    val playWhenReady: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val hasEnded: Boolean = false,
    val positionMs: Long = 0,
    val bufferedPositionMs: Long = 0,
    val durationMs: Long = C.TIME_UNSET,
    val speed: Float = 1f,
) {
    companion object {
        @JvmStatic
        fun of(player: Player): PlaybackState {
            val playbackState = player.playbackState

            return PlaybackState(
                playbackState = playbackState,
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying,
                isBuffering = playbackState == Player.STATE_BUFFERING,
                hasEnded = playbackState == Player.STATE_ENDED,
                positionMs = player.currentPosition,
                bufferedPositionMs = player.bufferedPosition,
                durationMs = player.duration,
                speed = player.playbackParameters.speed,
            )
        }
    }
}
