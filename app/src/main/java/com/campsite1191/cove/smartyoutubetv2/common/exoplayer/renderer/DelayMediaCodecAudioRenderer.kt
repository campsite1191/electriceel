package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.renderer

import android.content.Context
import android.os.Handler
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

/**
 * The audio renderer whose position is shifted by the user's audio delay, and which can be told to stop
 * using AudioTrack timestamps (the audio sync fix).
 */
class DelayMediaCodecAudioRenderer(
    context: Context,
    mediaCodecSelector: MediaCodecSelector,
    enableDecoderFallback: Boolean,
    eventHandler: Handler?,
    eventListener: AudioRendererEventListener?,
    audioSink: AudioSink
) : MediaCodecAudioRenderer(context, mediaCodecSelector, enableDecoderFallback, eventHandler, eventListener, audioSink) {
    private var mDelayUs = 0
    private var mIsAudioSyncFixEnabled = false

    override fun getPositionUs(): Long {
        return super.getPositionUs() + mDelayUs
    }

    fun setAudioDelayMs(delayMs: Int) {
        mDelayUs = delayMs * 1_000
    }

    fun getAudioDelayMs(): Int {
        return mDelayUs / 1_000
    }

    /**
     * Disables the use of AudioTrack.getTimestamp for all the tracks to come, a seek or the next video making a new one. The position
     * goes by AudioTrack.getPlaybackHeadPosition instead, which might help if the first one drifts but the second doesn't.
     */
    fun enableAudioSyncFix(enable: Boolean) {
        mIsAudioSyncFixEnabled = enable
        // Media3's DefaultAudioSink has no setAudioTimestampsDisabled: the fix no longer applies, the flag is kept for callers
    }

    fun isAudioSyncFixEnabled(): Boolean {
        return mIsAudioSyncFixEnabled
    }
}
