package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.campsite1191.cove.smartyoutubetv2.common.misc.TickleManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.TickleManager.TickleListener

class VolumeBooster(
    isEnabled: Boolean,
    private val volume: Float,
    private val player: ExoPlayer?
) : Player.Listener, TickleListener {
    private var enabled = isEnabled
    private var booster: LoudnessEnhancer? = null
    private var supported = false
    private var currentSessionId = -1
    private var gainMb = 0
    private var tickleCount = 0

    override fun onAudioSessionIdChanged(audioSessionId: Int) {
        if (Build.VERSION.SDK_INT < 19 || volume <= 1) {
            return
        }

        // NOTE: 5.1 audio cannot be boosted (format isn't supported error)
        val player = player
        if (player != null) {
            for (group in player.currentTracks.groups) {
                if (group.type == C.TRACK_TYPE_AUDIO && group.isSelected()) {
                    for (i in 0 until group.length) {
                        if (group.isTrackSelected(i) && group.getTrackFormat(i).channelCount > 2) {
                            return
                        }
                    }
                }
            }
        }

        Log.d(TAG, String.format("Audio session id is %s, supported gain %s", audioSessionId, LoudnessEnhancer.PARAM_TARGET_GAIN_MB))

        if (booster != null && audioSessionId == currentSessionId) {
            return // Already initialized for this session
        }

        currentSessionId = audioSessionId

        release()

        try {
            val newBooster = LoudnessEnhancer(audioSessionId)
            booster = newBooster
            newBooster.setEnabled(enabled)

            val gainMb = (20 * Math.log10((volume * 3).toDouble()) * 100).toInt()
            this.gainMb = gainMb
            newBooster.setTargetGain(gainMb)

            supported = true

            // DRIFT FIX: periodically reset the native compressor state.
            TickleManager.instance().addListener(this)
            tickleCount = 0
        } catch (e: Throwable) {
            // Cannot initialize effect engine
            if (e is RuntimeException || e is UnsatisfiedLinkError || e is NoClassDefFoundError || e is NoSuchFieldError) {
                e.printStackTrace()
                supported = false
            } else {
                throw e
            }
        }
    }

    /**
     * DRIFT FIX: AOSP's le_fx::AdaptiveDynamicRangeCompression accumulates compressor_gain_ <br></br>
     * multiplicatively using a Taylor-approximated exp(), so it drifts downward over long <br></br>
     * sessions and never recovers. Re-applying the target gain triggers <br></br>
     * EFFECT_CMD_SET_PARAM -> LE_reset() -> Initialize(), which resets compressor_gain_ to 1.0f.
     */
    @RequiresApi(19)
    override fun onTickle() {
        tickleCount++
        val booster = booster
        if (tickleCount > DRIFT_FIX_INTERVAL_MINUTES && booster != null && supported) {
            tickleCount = 0
            try {
                booster.setTargetGain(gainMb)
                Log.d(TAG, String.format("Drift fix: re-applied target gain %s mB", gainMb))
            } catch (e: RuntimeException) {
                e.printStackTrace()
            }
        }
    }

    fun isEnabled(): Boolean = enabled

    fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
        booster?.setEnabled(enabled)
    }

    fun isSupported(): Boolean = supported

    fun release() {
        TickleManager.instance().removeListener(this)
        val booster = booster
        if (booster != null) {
            booster.release()
            this.booster = null
        }
    }

    private companion object {
        const val TAG = "VolumeBooster"
        const val DRIFT_FIX_INTERVAL_MINUTES = 5
    }
}
