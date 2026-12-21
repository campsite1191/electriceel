package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector;

import android.media.MediaCodecInfo.CodecCapabilities;
import android.media.MediaCodecInfo.CodecProfileLevel;
import android.media.MediaFormat;

import androidx.media3.common.Format;
import androidx.media3.common.MimeTypes;
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.MediaCodecInfoBuilder.CodecCapabilitiesBuilder;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Media3's decoder capability checks: profile/level from the codec string and size/rate, hardware flag from MediaCodecInfo rather
 * than a codec name prefix (see TrackSelectorUtil#isFormatSupportedByHardwareDecoder and #isHdrFormatDecodable).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class FormatCapabilityTest {
    private static final int VP9_LEVEL_51 = 0x200;
    private static final int AV1_LEVEL_51 = 0x1000;

    @Test
    public void hardwareDecoderRequired() {
        Format format = video(MimeTypes.VIDEO_VP9, "vp9");

        assertTrue(TrackSelectorUtil.isFormatSupportedByHardwareDecoder(null, format,
                Collections.singletonList(decoder("c2.amlogic.vp9.decoder", MimeTypes.VIDEO_VP9, 3840, 2160))));
        assertFalse(TrackSelectorUtil.isFormatSupportedByHardwareDecoder(null, format,
                Collections.singletonList(decoder("c2.android.vp9.decoder", MimeTypes.VIDEO_VP9, 3840, 2160))));
    }

    @Test
    public void unreadDecoderListKeepsFormat() {
        Format format = video(MimeTypes.VIDEO_VP9, "vp9");

        assertTrue(TrackSelectorUtil.isFormatSupportedByHardwareDecoder(null, format, null));
        assertTrue(TrackSelectorUtil.isHdrFormatDecodable(null, hdrVideo("337", MimeTypes.VIDEO_VP9, "vp9.2"), null));
    }

    /**
     * YouTube's HDR VP9 codec string is "vp9.2", which Media3 can't parse: the decoder's profile decides
     */
    @Test
    public void vp9HdrNeedsHardwareProfile2() {
        Format format = hdrVideo("337", MimeTypes.VIDEO_VP9, "vp9.2");

        assertTrue(TrackSelectorUtil.isHdrFormatDecodable(null, format, Collections.singletonList(
                decoder("c2.amlogic.vp9.decoder", MimeTypes.VIDEO_VP9, 3840, 2160,
                        profile(CodecProfileLevel.VP9Profile2, VP9_LEVEL_51)))));
        assertFalse(TrackSelectorUtil.isHdrFormatDecodable(null, format, Collections.singletonList(
                decoder("OMX.Nvidia.vp9.decode", MimeTypes.VIDEO_VP9, 3840, 2160,
                        profile(CodecProfileLevel.VP9Profile0, VP9_LEVEL_51)))));
        // Software decoders don't count, even when they list profile 2
        assertFalse(TrackSelectorUtil.isHdrFormatDecodable(null, format, Collections.singletonList(
                decoder("OMX.google.vp9.decoder", MimeTypes.VIDEO_VP9, 3840, 2160,
                        profile(CodecProfileLevel.VP9Profile2, VP9_LEVEL_51)))));
    }

    @Test
    public void av1HdrNeedsMain10Hardware() {
        Format format = hdrVideo("699", MimeTypes.VIDEO_AV1, "av01.0.08M.10");

        assertTrue(TrackSelectorUtil.isHdrFormatDecodable(null, format, Collections.singletonList(
                decoder("c2.amlogic.av1.decoder", MimeTypes.VIDEO_AV1, 3840, 2160,
                        profile(CodecProfileLevel.AV1ProfileMain10, AV1_LEVEL_51)))));
        assertFalse(TrackSelectorUtil.isHdrFormatDecodable(null, format, Arrays.asList(
                decoder("c2.amlogic.av1.decoder", MimeTypes.VIDEO_AV1, 3840, 2160,
                        profile(CodecProfileLevel.AV1ProfileMain8, AV1_LEVEL_51)),
                decoder("c2.android.av1.decoder", MimeTypes.VIDEO_AV1, 3840, 2160,
                        profile(CodecProfileLevel.AV1ProfileMain10, AV1_LEVEL_51)))));
    }

    @Test
    public void decoderWithoutProfilesIsTaken() {
        Format format = hdrVideo("337", MimeTypes.VIDEO_VP9, "vp9.2");

        assertTrue(TrackSelectorUtil.isHdrFormatDecodable(null, format, Collections.singletonList(
                decoder("OMX.vendor.vp9.decoder", MimeTypes.VIDEO_VP9, 3840, 2160))));
    }

    private static Format video(String mimeType, String codecs) {
        return new Format.Builder()
                .setSampleMimeType(mimeType)
                .setCodecs(codecs)
                .build();
    }

    private static Format hdrVideo(String id, String mimeType, String codecs) {
        return new Format.Builder()
                .setId(id)
                .setSampleMimeType(mimeType)
                .setCodecs(codecs)
                .build();
    }

    private static MediaCodecInfo decoder(String name, String mimeType, int width, int height,
                                          CodecProfileLevel... profileLevels) {
        CodecCapabilities capabilities = CodecCapabilitiesBuilder.newBuilder()
                .setMediaFormat(MediaFormat.createVideoFormat(mimeType, width, height))
                .setColorFormats(new int[] {CodecCapabilities.COLOR_FormatYUV420Flexible})
                .setProfileLevels(profileLevels)
                .build();
        boolean softwareOnly = name.startsWith("OMX.google.") || name.startsWith("c2.android.");

        return MediaCodecInfo.newInstance(name, mimeType, mimeType, capabilities,
                !softwareOnly, softwareOnly, !softwareOnly, false, false);
    }

    private static CodecProfileLevel profile(int profile, int level) {
        CodecProfileLevel result = new CodecProfileLevel();
        result.profile = profile;
        result.level = level;
        return result;
    }
}
