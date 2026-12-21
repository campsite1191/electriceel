package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.renderer;

import androidx.media3.common.C;
import androidx.media3.exoplayer.ExoPlaybackException;
import androidx.media3.common.Format;
import androidx.media3.exoplayer.RendererConfiguration;
import androidx.media3.decoder.DecoderInputBuffer;
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector;
import androidx.media3.exoplayer.source.EmptySampleStream;
import androidx.media3.common.MimeTypes;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * Of a tunneled decoder, what it was given against the position: it shows the frames itself, so processOutputBuffer, which tells the
 * frames decoded to get there, never runs
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class DebugInfoMediaCodecVideoRendererTest {
    private static final Format FORMAT = new Format.Builder().setId(null).setSampleMimeType(MimeTypes.VIDEO_VP9).setCodecs(null).setAverageBitrate(Format.NO_VALUE).setMaxInputSize(Format.NO_VALUE).setWidth(1920).setHeight(1080).setFrameRate(60).build();

    /**
     * H5B64KBE, Y1D66CNW: 4 of 7 tunneled starts sent to a position froze, and how far each decoder had to decode to get there
     * couldn't be told. The first sample given after the position is set is the keyframe before it.
     */
    @Test
    public void howFarATunneledDecoderHadToGetToThePositionIsTold() throws Exception {
        DebugInfoMediaCodecVideoRenderer renderer = newRenderer();
        renderer.init(0, androidx.media3.exoplayer.analytics.PlayerId.UNSET, androidx.media3.common.util.Clock.DEFAULT);
        // A tunneled renderer is only enabled with an audio session under it (see MediaCodecVideoRenderer#onEnabled)
        java.lang.reflect.Field session = androidx.media3.exoplayer.video.MediaCodecVideoRenderer.class.getDeclaredField("tunnelingAudioSessionId");
        session.setAccessible(true);
        session.setInt(renderer, 1);
        // Media3's enable: positionUs, joining, mayRender, startPositionUs (the reset is to it), offsetUs, period
        renderer.enable(new RendererConfiguration(true), new Format[] {FORMAT}, new EmptySampleStream(), 0, false, false, 1_285_300_000, 0,
                new androidx.media3.exoplayer.source.MediaSource.MediaPeriodId(new Object()));
        // The codec the samples are queued to (see MediaCodecVideoRenderer#onQueueInputBuffer): none initializes one here,
        // and enabling cleared it (see MediaCodecRenderer#resetCodecStateForRelease), so it is told after enabling.
        java.lang.reflect.Field codec = androidx.media3.exoplayer.mediacodec.MediaCodecRenderer.class.getDeclaredField("codecInfo");
        codec.setAccessible(true);
        codec.set(renderer, androidx.media3.exoplayer.mediacodec.MediaCodecInfo.newInstance(
                "c2.test.vp9.decoder", MimeTypes.VIDEO_VP9, MimeTypes.VIDEO_VP9, null, false, false, false, false, false));

        assertNull(renderer.getTunneledFrames().keyframeBehindMs);

        renderer.onQueueInputBuffer(sample(1_280_000_000));
        renderer.onQueueInputBuffer(sample(1_280_016_000));
        assertEquals(Long.valueOf(5_300), renderer.getTunneledFrames().keyframeBehindMs);

        // Sent elsewhere: from the keyframe before that
        renderer.resetPosition(60_000_000, false);
        assertNull(renderer.getTunneledFrames().keyframeBehindMs);

        renderer.onQueueInputBuffer(sample(58_000_000));
        assertEquals(Long.valueOf(2_000), renderer.getTunneledFrames().keyframeBehindMs);
    }

    private static DebugInfoMediaCodecVideoRenderer newRenderer() {
        return new DebugInfoMediaCodecVideoRenderer(RuntimeEnvironment.getApplication(), MediaCodecSelector.DEFAULT, 0, false, null, null, 0);
    }

    private static DecoderInputBuffer sample(long timeUs) {
        DecoderInputBuffer buffer = new DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_DISABLED);
        buffer.timeUs = timeUs;
        buffer.setFlags(C.BUFFER_FLAG_KEY_FRAME);

        return buffer;
    }
}
