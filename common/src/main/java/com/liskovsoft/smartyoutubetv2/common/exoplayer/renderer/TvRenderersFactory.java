package com.liskovsoft.smartyoutubetv2.common.exoplayer.renderer;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.Build;
import androidx.annotation.Nullable;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.Renderer;
import androidx.media3.exoplayer.audio.AudioRendererEventListener;
import androidx.media3.exoplayer.audio.AudioSink;
import androidx.media3.exoplayer.audio.DefaultAudioSink;
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer;
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector;
import androidx.media3.exoplayer.text.TextOutput;
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer;
import androidx.media3.exoplayer.video.VideoRendererEventListener;
import com.liskovsoft.smartyoutubetv2.common.diagnostics.SilenceDetector;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.SentenceSubtitles;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.SoftwareMediaCodecSelector;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;

import java.util.ArrayList;

/**
 * The app's renderers: the audio delay and sync fixes, the frame-drop fixes of the TV boxes, and the
 * subtitles one sentence at a time.
 */
public class TvRenderersFactory extends DefaultRenderersFactory {
    private final PlayerData mPlayerData;
    private final PlayerTweaksData mPlayerTweaksData;
    private final SentenceSubtitles mSentenceSubtitles;
    private DebugInfoMediaCodecVideoRenderer mVideoRenderer;

    public TvRenderersFactory(Context activity) {
        super(activity);

        mPlayerData = PlayerData.instance(activity);
        mPlayerTweaksData = PlayerTweaksData.instance(activity);
        mSentenceSubtitles = new SentenceSubtitles(activity);

        setExtensionRendererMode(EXTENSION_RENDERER_MODE_ON);
        // Speed and pitch through the AudioTrack's own playback params where the device allows, instead of resampling:
        // Media3's audio sink falls back to its resampler when a track can't (see DefaultAudioSink).
        setEnableAudioOutputPlaybackParameters(true);
        // A codec that can't be started falls back to the next one for the format, instead of failing the playback:
        // the device's software decoder takes what its hardware decoder won't.
        setEnableDecoderFallback(true);

        if (mPlayerTweaksData.isSWDecoderForced()) {
            setMediaCodecSelector(new SoftwareMediaCodecSelector());
        }
    }

    /**
     * A copy of the decoded sound for the diagnostics (see SilenceDetector): the sound itself isn't changed
     */
    @Override
    protected AudioSink buildAudioSink(Context context, boolean enableFloatOutput, boolean enableAudioTrackPlaybackParams) {
        return new DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(new androidx.media3.common.audio.AudioProcessor[] {SilenceDetector.createProcessor()})
                .build();
    }

    @Override
    protected void buildAudioRenderers(Context context, int extensionRendererMode, MediaCodecSelector mediaCodecSelector,
                                       boolean enableDecoderFallback, AudioSink audioSink, Handler eventHandler,
                                       AudioRendererEventListener eventListener, ArrayList<Renderer> out) {
        super.buildAudioRenderers(context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback, audioSink, eventHandler, eventListener, out);

        if ((mPlayerData.getAudioDelayMs() == 0 || !mPlayerData.isAudioDelayEnabled()) && !mPlayerTweaksData.isAudioSyncFixEnabled()) {
            return;
        }

        DelayMediaCodecAudioRenderer audioRenderer =
                new DelayMediaCodecAudioRenderer(context, mediaCodecSelector, enableDecoderFallback,
                        eventHandler, eventListener, audioSink);

        audioRenderer.setAudioDelayMs(mPlayerData.isAudioDelayEnabled() ? mPlayerData.getAudioDelayMs() : 0);
        audioRenderer.enableAudioSyncFix(mPlayerTweaksData.isAudioSyncFixEnabled());

        replaceAudioRenderer(out, audioRenderer);
    }

    @Override
    protected void buildVideoRenderers(Context context, int extensionRendererMode, MediaCodecSelector mediaCodecSelector,
                                       boolean enableDecoderFallback, Handler eventHandler, VideoRendererEventListener eventListener,
                                       long allowedVideoJoiningTimeMs, ArrayList<Renderer> out) {
        super.buildVideoRenderers(context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback,
                eventHandler, eventListener, allowedVideoJoiningTimeMs, out);

        MediaCodecVideoRenderer.Builder builder = createVideoRendererBuilder(context, mediaCodecSelector, enableDecoderFallback,
                eventHandler, eventListener, allowedVideoJoiningTimeMs);

        if (!mPlayerTweaksData.isAmazonFrameDropFixEnabled() && !mPlayerTweaksData.isAmlogicFixEnabled()) {
            // Improve performance a bit by eliminating some if conditions presented in tweaks.
            // But we need to obtain codec real name somehow. So use interceptor below.

            DebugInfoMediaCodecVideoRenderer videoRenderer = new DebugInfoMediaCodecVideoRenderer(builder);

            videoRenderer.enableSetOutputSurfaceWorkaround(true); // Force enable?

            replaceVideoRenderer(out, videoRenderer);
            mVideoRenderer = videoRenderer;

            return;
        }

        TweaksMediaCodecVideoRenderer videoRenderer = new TweaksMediaCodecVideoRenderer(builder);

        videoRenderer.enableFrameDropFix(mPlayerTweaksData.isAmazonFrameDropFixEnabled());
        videoRenderer.enableAmlogicFix(mPlayerTweaksData.isAmlogicFixEnabled());
        videoRenderer.enableSetOutputSurfaceWorkaround(true); // Force enable?

        replaceVideoRenderer(out, videoRenderer);
        mVideoRenderer = videoRenderer;
    }

    /**
     * The custom renderer's Media3 builder: the same settings DefaultRenderersFactory gives its own video renderer, plus the
     * Android 14+ decode-only input flag so decoders can drop skipped-to-position samples without decoding them (see
     * MediaCodecVideoRenderer.Builder#experimentalSetEnableMediaCodecBufferDecodeOnlyFlag). Built through the builder instead of
     * the deprecated constructor so Media3's newer frame-release knobs aren't bypassed.
     */
    private static MediaCodecVideoRenderer.Builder createVideoRendererBuilder(Context context, MediaCodecSelector mediaCodecSelector,
                                                                              boolean enableDecoderFallback, Handler eventHandler,
                                                                              VideoRendererEventListener eventListener,
                                                                              long allowedVideoJoiningTimeMs) {
        MediaCodecVideoRenderer.Builder builder = new MediaCodecVideoRenderer.Builder(context)
                .setMediaCodecSelector(mediaCodecSelector)
                .setAllowedJoiningTimeMs(allowedVideoJoiningTimeMs)
                .setEnableDecoderFallback(enableDecoderFallback)
                .setEventHandler(eventHandler)
                .setEventListener(eventListener)
                .setMaxDroppedFramesToNotify(MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY)
                .setEarlySchedulingThresholdUs(MediaCodecVideoRenderer.DEFAULT_EARLY_SCHEDULING_THRESHOLD_US);

        if (Build.VERSION.SDK_INT >= 34) {
            builder.experimentalSetEnableMediaCodecBufferDecodeOnlyFlag(true);
        }

        return builder;
    }

    /**
     * Subtitles one sentence at a time, if enabled (see SentenceSubtitles)
     */
    @Override
    protected void buildTextRenderers(Context context, TextOutput output, Looper outputLooper, @ExtensionRendererMode int extensionRendererMode,
                                      ArrayList<Renderer> out) {
        out.add(mSentenceSubtitles.createRenderer(output, outputLooper));
    }

    /**
     * What shows the subtitles one sentence at a time: once the player has been created with this factory, it's to be given the player.
     */
    public SentenceSubtitles getSentenceSubtitles() {
        return mSentenceSubtitles;
    }

    /**
     * The video renderer built for the player, once the player has been created with this factory.
     */
    @Nullable
    public DebugInfoMediaCodecVideoRenderer getVideoRenderer() {
        return mVideoRenderer;
    }

    /**
     * Puts the app's renderer in the place of the one Media3 built of its kind: the position and the
     * order of the renderers stay.
     */
    private static void replaceVideoRenderer(ArrayList<Renderer> renderers, MediaCodecVideoRenderer videoRenderer) {
        replaceRenderer(renderers, videoRenderer, MediaCodecVideoRenderer.class);
    }

    private static void replaceAudioRenderer(ArrayList<Renderer> renderers, MediaCodecAudioRenderer audioRenderer) {
        replaceRenderer(renderers, audioRenderer, MediaCodecAudioRenderer.class);
    }

    private static void replaceRenderer(ArrayList<Renderer> renderers, Renderer replacement, Class<? extends Renderer> kind) {
        if (renderers == null || replacement == null) {
            return;
        }

        int index = 0;

        for (Renderer renderer : renderers) {
            if (kind.isInstance(renderer)) {
                renderers.set(index, replacement);
                return;
            }

            index++;
        }
    }
}
