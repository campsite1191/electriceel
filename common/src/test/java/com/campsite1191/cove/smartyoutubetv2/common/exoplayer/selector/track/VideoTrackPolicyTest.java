package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.track;

import androidx.media3.common.Format;
import androidx.media3.common.Metadata;
import androidx.media3.common.MimeTypes;
import com.campsite1191.cove.smartyoutubetv2.sabr.parser.models.SabrFormatMetadata;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertTrue;

/**
 * The video selection policy ranking (see VideoTrack#compareByPolicy): real height, frame rate, HDR format,
 * Premium flag, codec group ([AV1/VP9] over HEVC over AVC), bitrate, codec efficiency.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class VideoTrackPolicyTest {
    @Test
    public void resolutionBeatsFpsAndBitrate() {
        assertAbove(
                video("313", MimeTypes.VIDEO_VP9, "vp9", 5_000_000, 3840, 2160, 30),
                video("137", MimeTypes.VIDEO_H264, "avc1.640028", 20_000_000, 1920, 1080, 60));
    }

    @Test
    public void fpsBeatsHdr() {
        assertAbove(
                video("316", MimeTypes.VIDEO_VP9, "vp9", 10_000_000, 3840, 2160, 60),
                video("337", MimeTypes.VIDEO_VP9, "vp9.2", 10_000_000, 3840, 2160, 30));
    }

    @Test
    public void hdrBeatsSdrAtSameFps() {
        assertAbove(
                video("337", MimeTypes.VIDEO_VP9, "vp9.2", 10_000_000, 3840, 2160, 60),
                video("316", MimeTypes.VIDEO_VP9, "vp9", 10_000_000, 3840, 2160, 60));
    }

    @Test
    public void dolbyVisionBeatsHdr() {
        assertAbove(
                video("778", MimeTypes.VIDEO_DOLBY_VISION, "dvh1.05.06", 10_000_000, 3840, 2160, 60),
                video("337", MimeTypes.VIDEO_VP9, "vp9.2", 20_000_000, 3840, 2160, 60));
    }

    @Test
    public void hdrBeatsPremiumSdr() {
        assertAbove(
                video("337", MimeTypes.VIDEO_VP9, "vp9.2", 8_000_000, 1920, 1080, 60),
                video("356", MimeTypes.VIDEO_VP9, "vp9", 20_000_000, 1920, 1080, 60));
    }

    @Test
    public void premiumBeatsRegularAcrossCodecs() {
        assertAbove(
                video("712", MimeTypes.VIDEO_AV1, "av01.0.08M.10", 3_000_000, 1920, 1080, 30),
                video("248", MimeTypes.VIDEO_VP9, "vp9", 8_000_000, 1920, 1080, 30));
    }

    @Test
    public void codecGroupBeatsBitrate() {
        assertAbove(
                video("399", MimeTypes.VIDEO_AV1, "av01.0.08M.10", 1_000_000, 1920, 1080, 30),
                video("788", MimeTypes.VIDEO_H265, "hvc1.1.6.L120.B0", 20_000_000, 1920, 1080, 30));
        assertAbove(
                video("788", MimeTypes.VIDEO_H265, "hvc1.1.6.L120.B0", 1_000_000, 1920, 1080, 30),
                video("137", MimeTypes.VIDEO_H264, "avc1.640028", 20_000_000, 1920, 1080, 30));
    }

    @Test
    public void bitrateDecidesAv1VsVp9() {
        assertAbove(
                video("399", MimeTypes.VIDEO_AV1, "av01.0.08M.10", 10_000_000, 1920, 1080, 30),
                video("248", MimeTypes.VIDEO_VP9, "vp9", 5_000_000, 1920, 1080, 30));
        assertAbove(
                video("248", MimeTypes.VIDEO_VP9, "vp9", 10_000_000, 1920, 1080, 30),
                video("399", MimeTypes.VIDEO_AV1, "av01.0.08M.10", 5_000_000, 1920, 1080, 30));
    }

    @Test
    public void bitrateDecidesWithinPremiumToo() {
        assertAbove(
                video("356", MimeTypes.VIDEO_VP9, "vp9", 15_000_000, 1920, 1080, 60),
                video("712", MimeTypes.VIDEO_AV1, "av01.0.08M.10", 6_000_000, 1920, 1080, 60));
    }

    @Test
    public void exactBitrateTie_codecEfficiencyDecides() {
        // Within the [AV1/VP9] group: AV1 first
        assertAbove(
                video("399", MimeTypes.VIDEO_AV1, "av01.0.08M.10", 5_000_000, 1920, 1080, 30),
                video("248", MimeTypes.VIDEO_VP9, "vp9", 5_000_000, 1920, 1080, 30));
        // Across groups the group decides first, tie or not: VP9 (group A) over HEVC (group B)
        assertAbove(
                video("248", MimeTypes.VIDEO_VP9, "vp9", 5_000_000, 1920, 1080, 30),
                video("788", MimeTypes.VIDEO_H265, "hvc1.1.6.L120.B0", 5_000_000, 1920, 1080, 30));
    }

    @Test
    public void realResolutionBeatsAiUpscaleAtSameHeight() {
        assertAbove(
                video("137", MimeTypes.VIDEO_H264, "avc1.640028", 20_000_000, 1920, 1080, 30),
                srVideo("137-sr", MimeTypes.VIDEO_H264, "avc1.640028", 20_000_000, 1920, 1080, 30));
    }

    @Test
    public void aiUpscaleStillBeatsLowerRealResolution() {
        assertAbove(
                srVideo("sr-2160", MimeTypes.VIDEO_VP9, "vp9", 10_000_000, 3840, 2160, 30),
                video("137", MimeTypes.VIDEO_H264, "avc1.640028", 20_000_000, 1920, 1080, 30));
    }

    private static void assertAbove(final Format above, final Format below) {
        assertTrue(VideoTrack.compareByPolicy(track(above), track(below)) > 0);
        assertTrue(VideoTrack.compareByPolicy(track(below), track(above)) < 0);
    }

    private static MediaTrack track(final Format format) {
        final var track = new VideoTrack(0);
        track.format = format;

        return track;
    }

    private static Format video(final String id, final String mimeType, final String codecs, final int bitrate, final int width, final int height, final int frameRate) {
        return new Format.Builder().setId(id).setSampleMimeType(mimeType).setCodecs(codecs).setAverageBitrate(bitrate).setMaxInputSize(Format.NO_VALUE).setWidth(width).setHeight(height).setFrameRate(frameRate).build();
    }

    private static Format srVideo(final String id, final String mimeType, final String codecs, final int bitrate, final int width, final int height, final int frameRate) {
        return video(id, mimeType, codecs, bitrate, width, height, frameRate).buildUpon()
                .setMetadata(new Metadata(new SabrFormatMetadata(null, null, 0, false, false, true)))
                .build();
    }
}
