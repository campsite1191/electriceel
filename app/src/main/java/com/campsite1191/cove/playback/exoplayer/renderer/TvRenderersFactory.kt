package com.campsite1191.cove.playback.exoplayer.renderer

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint
import com.campsite1191.cove.playback.exoplayer.other.SentenceSubtitles
import com.campsite1191.cove.playback.exoplayer.selector.SoftwareMediaCodecSelector

/**
 * The app's renderers: the audio delay and sync fixes, the frame-drop fixes of the TV boxes, and the
 * subtitles one sentence at a time.
 */
class TvRenderersFactory(activity: Context) : DefaultRenderersFactory(activity) {
    private val playerData = PlayerDataEntryPoint.from(activity)
    private val playerTweaksDataValue = PlayerTweaksDataEntryPoint.from(activity)
    private val sentenceSubtitlesValue = SentenceSubtitles(activity)
    private var videoRendererValue: DebugInfoMediaCodecVideoRenderer? = null

    init {
        // No extension decoders are packaged (none are published, and the platform's decoders cover the TV's codecs): nothing to load
        setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
        // Speed and pitch through the AudioTrack's own playback params where the device allows, instead of resampling:
        // Media3's audio sink falls back to its resampler when a track can't (see DefaultAudioSink).
        setEnableAudioOutputPlaybackParameters(true)
        // A codec that can't be started falls back to the next one for the format, instead of failing the playback:
        // the device's software decoder takes what its hardware decoder won't.
        setEnableDecoderFallback(true)

        if (playerTweaksDataValue.isSWDecoderForced) {
            setMediaCodecSelector(SoftwareMediaCodecSelector())
        }
    }

    /**
     * The audio sink as Media3's: float output, and the AudioTrack's own playback parameters where the device allows them
     */
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean
    ): AudioSink = DefaultAudioSink.Builder(context)
        .setEnableFloatOutput(enableFloatOutput)
        .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
        .build()

    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>
    ) {
        super.buildAudioRenderers(
            context,
            extensionRendererMode,
            mediaCodecSelector,
            enableDecoderFallback,
            audioSink,
            eventHandler,
            eventListener,
            out
        )

        if ((playerData.audioDelayMs == 0 || !playerData.isAudioDelayEnabled) && !playerTweaksDataValue.isAudioSyncFixEnabled) {
            return
        }

        val audioRenderer = DelayMediaCodecAudioRenderer(
            context,
            mediaCodecSelector,
            enableDecoderFallback,
            eventHandler,
            eventListener,
            audioSink
        )

        audioRenderer.updateAudioDelayMs(if (playerData.isAudioDelayEnabled) playerData.audioDelayMs else 0)
        audioRenderer.enableAudioSyncFix(playerTweaksDataValue.isAudioSyncFixEnabled)

        replaceAudioRenderer(out, audioRenderer)
    }

    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>
    ) {
        super.buildVideoRenderers(
            context,
            extensionRendererMode,
            mediaCodecSelector,
            enableDecoderFallback,
            eventHandler,
            eventListener,
            allowedVideoJoiningTimeMs,
            out
        )

        val builder = createVideoRendererBuilder(
            context,
            mediaCodecSelector,
            enableDecoderFallback,
            eventHandler,
            eventListener,
            allowedVideoJoiningTimeMs
        )

        if (!playerTweaksDataValue.isAmazonFrameDropFixEnabled && !playerTweaksDataValue.isAmlogicFixEnabled) {
            // Improve performance a bit by eliminating some if conditions presented in tweaks.
            // But we need to obtain codec real name somehow. So use interceptor below.
            val videoRenderer = DebugInfoMediaCodecVideoRenderer(builder)

            videoRenderer.enableSetOutputSurfaceWorkaround(true) // Force enable?

            replaceVideoRenderer(out, videoRenderer)
            videoRendererValue = videoRenderer

            return
        }

        val videoRenderer = TweaksMediaCodecVideoRenderer(builder)

        videoRenderer.enableFrameDropFix(playerTweaksDataValue.isAmazonFrameDropFixEnabled)
        videoRenderer.enableAmlogicFix(playerTweaksDataValue.isAmlogicFixEnabled)
        videoRenderer.enableSetOutputSurfaceWorkaround(true) // Force enable?

        replaceVideoRenderer(out, videoRenderer)
        videoRendererValue = videoRenderer
    }

    /**
     * Subtitles one sentence at a time, if enabled (see SentenceSubtitles)
     */
    override fun buildTextRenderers(
        context: Context,
        output: TextOutput,
        outputLooper: Looper,
        extensionRendererMode: Int,
        out: ArrayList<Renderer>
    ) {
        out.add(sentenceSubtitlesValue.createRenderer(output, outputLooper))
    }

    /**
     * What shows the subtitles one sentence at a time: once the player has been created with this factory, it's to be given the player.
     */
    val sentenceSubtitles: SentenceSubtitles get() = sentenceSubtitlesValue

    /**
     * The video renderer built for the player, once the player has been created with this factory.
     */
    val videoRendererProp: DebugInfoMediaCodecVideoRenderer? get() = videoRendererValue

    companion object {
        /**
         * The custom renderer's Media3 builder: the same settings DefaultRenderersFactory gives its own video renderer, plus the
         * Android 14+ decode-only input flag so decoders can drop skipped-to-position samples without decoding them (see
         * MediaCodecVideoRenderer.Builder#experimentalSetEnableMediaCodecBufferDecodeOnlyFlag). Built through the builder instead of
         * the deprecated constructor so Media3's newer frame-release knobs aren't bypassed.
         */
        private fun createVideoRendererBuilder(
            context: Context,
            mediaCodecSelector: MediaCodecSelector,
            enableDecoderFallback: Boolean,
            eventHandler: Handler,
            eventListener: VideoRendererEventListener,
            allowedVideoJoiningTimeMs: Long
        ): MediaCodecVideoRenderer.Builder {
            val builder = MediaCodecVideoRenderer.Builder(context)
                .setMediaCodecSelector(mediaCodecSelector)
                .setAllowedJoiningTimeMs(allowedVideoJoiningTimeMs)
                .setEnableDecoderFallback(enableDecoderFallback)
                .setEventHandler(eventHandler)
                .setEventListener(eventListener)
                .setMaxDroppedFramesToNotify(DefaultRenderersFactory.MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY)
                .setEarlySchedulingThresholdUs(MediaCodecVideoRenderer.DEFAULT_EARLY_SCHEDULING_THRESHOLD_US)
                // AV1 frames say which frames others depend on: a dropped frame is skipped through instead of decoded for nothing
                .experimentalSetParseAv1SampleDependencies(true)

            if (Build.VERSION.SDK_INT >= 34) {
                builder.experimentalSetEnableMediaCodecBufferDecodeOnlyFlag(true)
            }

            return builder
        }

        /**
         * Puts the app's renderer in the place of the one Media3 built of its kind: the position and the
         * order of the renderers stay.
         */
        private fun replaceVideoRenderer(renderers: ArrayList<Renderer>, videoRenderer: MediaCodecVideoRenderer) {
            replaceRenderer(renderers, videoRenderer, MediaCodecVideoRenderer::class.java)
        }

        private fun replaceAudioRenderer(renderers: ArrayList<Renderer>, audioRenderer: MediaCodecAudioRenderer) {
            replaceRenderer(renderers, audioRenderer, MediaCodecAudioRenderer::class.java)
        }

        private fun replaceRenderer(renderers: ArrayList<Renderer>?, replacement: Renderer?, kind: Class<out Renderer>) {
            if (renderers == null || replacement == null) {
                return
            }

            for ((index, renderer) in renderers.withIndex()) {
                if (kind.isInstance(renderer)) {
                    renderers[index] = replacement
                    return
                }
            }
        }
    }
}
