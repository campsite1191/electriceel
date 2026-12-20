package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector;

import android.media.MediaCodecInfo.CodecCapabilities;
import android.media.MediaFormat;

import androidx.media3.common.Format;
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo;
import androidx.media3.common.MimeTypes;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.MediaCodecInfoBuilder.CodecCapabilitiesBuilder;

import java.util.Collections;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * A video type the device has no decoder for is left out, even with every format unlocked (see TrackSelectorUtil#hasNoDecoder).
 * HYWXH932 #1-#3: an AV1 720p30 preset on a box with no video/av01 failed at decoder init 9 times.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class NoDecoderTest {
    private static final MediaCodecInfo ALLWINNER_AVC = decoder("OMX.allwinner.video.decoder.avc", MimeTypes.VIDEO_H264);
    private static final MediaCodecInfo ALLWINNER_VP9 = decoder("OMX.allwinner.video.decoder.vp9", MimeTypes.VIDEO_VP9);

    @Test
    public void av1OnABoxWithNone_hasNoDecoder() {
        assertTrue(TrackSelectorUtil.hasNoDecoder(Collections.emptyList(), Collections.singletonList(ALLWINNER_AVC)));
    }

    @Test
    public void vp9WithItsDecoder_isKept() {
        assertFalse(TrackSelectorUtil.hasNoDecoder(Collections.singletonList(ALLWINNER_VP9), Collections.singletonList(ALLWINNER_AVC)));
    }

    /**
     * No AVC decoder listed either: the list says nothing (e.g. a test's), nothing's left out
     */
    @Test
    public void anEmptyList_saysNothing() {
        assertFalse(TrackSelectorUtil.hasNoDecoder(Collections.emptyList(), Collections.emptyList()));
        assertFalse(TrackSelectorUtil.hasNoDecoder(null, Collections.singletonList(ALLWINNER_AVC)));
    }

    @Test
    public void audioAndDolbyVision_areNotChecked() {
        assertFalse(TrackSelectorUtil.hasNoDecoder(new Format.Builder().setId("251").setSampleMimeType(MimeTypes.AUDIO_OPUS).setCodecs("opus").setAverageBitrate(160_000).setMaxInputSize(Format.NO_VALUE).setChannelCount(2).setSampleRate(48_000).setSelectionFlags(0).setLanguage("en").build()));
        assertFalse(TrackSelectorUtil.hasNoDecoder(new Format.Builder().setId("dv").setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION).setCodecs("dvhe.05.06").setAverageBitrate(8_000_000).setMaxInputSize(Format.NO_VALUE).setWidth(3840).setHeight(2160).setFrameRate(24).build()));
    }

    private static MediaCodecInfo decoder(String name, String mimeType) {
        CodecCapabilities capabilities = CodecCapabilitiesBuilder.newBuilder()
                .setMediaFormat(MediaFormat.createVideoFormat(mimeType, 3840, 2160))
                .setColorFormats(new int[] {CodecCapabilities.COLOR_FormatYUV420Flexible})
                .build();

        return MediaCodecInfo.newInstance(name, mimeType, mimeType, capabilities, false, false, false, false, false);
    }
}
