package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector;

import androidx.media3.common.Format;
import androidx.media3.common.MimeTypes;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The Premium (enhanced bitrate) mark: the native itags over DASH/SABR, and the qualityLabel
 * a SABR format keeps as its label (see TrackSelectorUtil#isHighBitrateFormat).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class HighBitrateFormatTest {
    @Test
    public void nativePremiumItags_marked() {
        assertTrue(TrackSelectorUtil.isHighBitrateFormat(video("356", MimeTypes.VIDEO_VP9, "vp9")));
        assertTrue(TrackSelectorUtil.isHighBitrateFormat(video("721", MimeTypes.VIDEO_AV1, "av01")));
        assertTrue(TrackSelectorUtil.isHighBitrateFormat(video("712", MimeTypes.VIDEO_AV1, "av01")));
    }

    @Test
    public void premiumItag_suffixes_marked() {
        assertTrue(TrackSelectorUtil.isHighBitrateITag("356-vb"));
        assertFalse(TrackSelectorUtil.isHighBitrateITag("248-drc"));
        assertFalse(TrackSelectorUtil.isHighBitrateITag(null));
    }

    @Test
    public void premiumQualityLabel_marked() {
        assertTrue(TrackSelectorUtil.isHighBitrateFormat(
                video("248", MimeTypes.VIDEO_VP9, "vp9").buildUpon().setLabel("1080p Premium").build()));
        assertFalse(TrackSelectorUtil.isHighBitrateFormat(
                video("248", MimeTypes.VIDEO_VP9, "vp9").buildUpon().setLabel("1080p").build()));
    }

    @Test
    public void regularFormats_unmarked() {
        assertFalse(TrackSelectorUtil.isHighBitrateFormat(video("248", MimeTypes.VIDEO_VP9, "vp9")));
        assertFalse(TrackSelectorUtil.isHighBitrateFormat(video("399", MimeTypes.VIDEO_AV1, "av01")));
        // A positional HLS variant index alone is not Premium
        assertFalse(TrackSelectorUtil.isHighBitrateFormat(video("15", MimeTypes.VIDEO_VP9, "vp9")));
        assertFalse(TrackSelectorUtil.isHighBitrateFormat(null));
    }

    @Test
    public void trackName_marksOnlyPremium() {
        assertTrue(TrackSelectorUtil.buildTrackNameShort(video("356", MimeTypes.VIDEO_VP9, "vp9"))
                .toString().contains(TrackSelectorUtil.HIGH_BITRATE_MARK));
        assertFalse(TrackSelectorUtil.buildTrackNameShort(video("248", MimeTypes.VIDEO_VP9, "vp9"))
                .toString().contains(TrackSelectorUtil.HIGH_BITRATE_MARK));
    }

    private static Format video(final String id, final String mimeType, final String codecs) {
        return new Format.Builder().setId(id).setSampleMimeType(mimeType).setCodecs(codecs).setAverageBitrate(8_000_000).setMaxInputSize(Format.NO_VALUE).setWidth(1920).setHeight(1080).setFrameRate(30).build();
    }
}
