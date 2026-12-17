package com.liskovsoft.smartyoutubetv2.common.exoplayer.other

import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.ScrubbingModeParameters
import com.liskovsoft.sharedutils.mylogger.Log

/**
 * Media3's scrubbing mode, on only while a seek gesture lasts: the decoder steps through seeks
 * faster, at a lower accuracy, and returns to normal playback after.
 */
object ScrubbingMode {
    private const val TAG = "ScrubbingMode"

    @JvmStatic
    fun configure(player: ExoPlayer) {
        player.setScrubbingModeParameters(
            ScrubbingModeParameters.Builder()
                // Silent and without subtitles: only the picture steps
                .setDisabledTrackTypes(setOf(C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_TEXT))
                .setShouldIncreaseCodecOperatingRate(true)
                .setShouldEnableDynamicScheduling(true)
                .build()
        )
    }

    @JvmStatic
    fun setEnabled(player: Player?, enabled: Boolean) {
        val exoPlayer = player as? ExoPlayer ?: return

        if (exoPlayer.isScrubbingModeEnabled == enabled) {
            return
        }

        Log.d(TAG, "Scrubbing mode %s", enabled)
        exoPlayer.setScrubbingModeEnabled(enabled)
    }
}
