package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.renderer

import android.content.Context
import android.os.Handler
import android.util.Log
import androidx.media3.common.Format
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener

/**
 * The video renderer of the TV boxes' workarounds: the frame drop fix of the SurfaceView and the
 * Amlogic codec's input size.
 */
class TweaksMediaCodecVideoRenderer(builder: MediaCodecVideoRenderer.Builder) : DebugInfoMediaCodecVideoRenderer(builder) {
    private var mIsFrameDropFixEnabled = false
    private var mIsAmlogicFixEnabled = false

    constructor(
        context: Context,
        mediaCodecSelector: MediaCodecSelector,
        allowedJoiningTimeMs: Long,
        enableDecoderFallback: Boolean,
        eventHandler: Handler?,
        eventListener: VideoRendererEventListener?,
        maxDroppedFramesToNotify: Int
    ) : this(
        MediaCodecVideoRenderer.Builder(context)
            .setMediaCodecSelector(mediaCodecSelector)
            .setAllowedJoiningTimeMs(allowedJoiningTimeMs)
            .setEnableDecoderFallback(enableDecoderFallback)
            .setEventHandler(eventHandler)
            .setEventListener(eventListener)
            .setMaxDroppedFramesToNotify(maxDroppedFramesToNotify)
    )

    override fun renderOutputBufferV21(codec: MediaCodecAdapter, index: Int, presentationTimeUs: Long, releaseTimeNs: Long) {
        // Fix frame drops on SurfaceView
        // https://github.com/google/ExoPlayer/issues/6348
        // https://developer.android.com/reference/android/media/MediaCodec#releaseOutputBuffer(int,%20long)
        super.renderOutputBufferV21(codec, index, presentationTimeUs, if (mIsFrameDropFixEnabled) 0 else releaseTimeNs)
    }

    override fun getCodecMaxValues(
        codecInfo: MediaCodecInfo,
        format: Format,
        streamFormats: Array<Format>
    ): MediaCodecVideoRenderer.CodecMaxValues {
        val maxValues = super.getCodecMaxValues(codecInfo, format, streamFormats)

        if (mIsAmlogicFixEnabled && (maxValues.width < 1920 || maxValues.height < 1089)) {
            Log.d(TAG, "Applying Amlogic fix...")
            return MediaCodecVideoRenderer.CodecMaxValues(
                maxOf(maxValues.width, 1920),
                maxOf(maxValues.height, 1089),
                maxValues.inputSize
            )
        }

        return maxValues
    }

    fun enableFrameDropFix(enabled: Boolean) {
        mIsFrameDropFixEnabled = enabled
    }

    fun enableAmlogicFix(enabled: Boolean) {
        mIsAmlogicFixEnabled = enabled
    }

    companion object {
        private val TAG = TweaksMediaCodecVideoRenderer::class.java.simpleName
    }
}
