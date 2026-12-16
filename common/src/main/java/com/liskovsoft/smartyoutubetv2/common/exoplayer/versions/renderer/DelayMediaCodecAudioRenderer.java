package com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.renderer;

import android.content.Context;
import android.os.Handler;
import androidx.annotation.Nullable;
import androidx.media3.exoplayer.audio.AudioRendererEventListener;
import androidx.media3.exoplayer.audio.AudioSink;
import androidx.media3.exoplayer.audio.DefaultAudioSink;
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer;
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector;

public class DelayMediaCodecAudioRenderer extends MediaCodecAudioRenderer {
    private static final String TAG = DelayMediaCodecAudioRenderer.class.getSimpleName();
    private int mDelayUs;
    private final AudioSink mAudioSink;
    private boolean mIsAudioSyncFixEnabled;

    // Exo 2.9
    //public CustomMediaCodecAudioRenderer(Context context, MediaCodecSelector mediaCodecSelector,
    //                                           @Nullable DrmSessionManager<FrameworkMediaCrypto> drmSessionManager,
    //                                           boolean playClearSamplesWithoutKeys, @Nullable Handler eventHandler,
    //                                           @Nullable AudioRendererEventListener eventListener, AudioSink audioSink) {
    //    super(context, mediaCodecSelector, drmSessionManager, playClearSamplesWithoutKeys, eventHandler, eventListener, audioSink);
    //}

    public DelayMediaCodecAudioRenderer(Context context, MediaCodecSelector mediaCodecSelector,
                                        boolean enableDecoderFallback, @Nullable Handler eventHandler,
                                        @Nullable AudioRendererEventListener eventListener, AudioSink audioSink) {
        super(context, mediaCodecSelector, enableDecoderFallback, eventHandler, eventListener, audioSink);
        mAudioSink = audioSink;
    }

    // Exo 2.12, 2.13
    //public DelayMediaCodecAudioRenderer(Context context, MediaCodecSelector mediaCodecSelector,
    //                                        boolean enableDecoderFallback, @Nullable Handler eventHandler,
    //                                        @Nullable AudioRendererEventListener eventListener, AudioSink audioSink) {
    //    super(context, mediaCodecSelector, enableDecoderFallback, eventHandler, eventListener, audioSink);
    //}

    @Override
    public long getPositionUs() {
        return super.getPositionUs() + mDelayUs;
    }

    public void setAudioDelayMs(int delayMs) {
        mDelayUs = delayMs * 1_000;
    }

    public int getAudioDelayMs() {
        return mDelayUs / 1_000;
    }

    /**
     * Disables the use of AudioTrack.getTimestamp for all the tracks to come, a seek or the next video making a new one. The position goes
     * by AudioTrack.getPlaybackHeadPosition instead, which might help if the first one drifts but the second one doesn't.
     */
    public void enableAudioSyncFix(boolean enable) {
        mIsAudioSyncFixEnabled = enable;

        // Media3's DefaultAudioSink has no setAudioTimestampsDisabled: the fix no longer applies, the flag is kept for callers
    }

    public boolean isAudioSyncFixEnabled() {
        return mIsAudioSyncFixEnabled;
    }
}
