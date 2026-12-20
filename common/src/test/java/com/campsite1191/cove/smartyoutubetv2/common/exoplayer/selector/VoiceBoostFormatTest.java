package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector;

import android.os.Parcel;

import androidx.media3.common.Format;
import androidx.media3.common.MimeTypes;
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.track.AudioTrack;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class VoiceBoostFormatTest {
    @After
    public void tearDown() {
        TrackSelectorUtil.setVoiceBoostMark(null);
    }

    @Test
    public void isVb_readsTheFormatField() {
        assertTrue(TrackSelectorUtil.isVb(audio("251", 140_000, false, true)));
        assertFalse(TrackSelectorUtil.isVb(audio("251", 140_000, false, false)));
        assertFalse(TrackSelectorUtil.isVb(null));
    }

    @Test
    public void isVb_readsTheMpdIdSuffix() {
        assertTrue(TrackSelectorUtil.isVb(audio("251-vb", 140_000, false, false)));
    }

    @Test
    public void mpdIdOfDrcVoiceBoost_isBothDrcAndVoiceBoost() {
        Format format = audio("251-vb-drc", 140_000, false, false);

        assertTrue(TrackSelectorUtil.isDrc(format));
        assertTrue(TrackSelectorUtil.isVb(format));
    }

    @Test
    public void isVb_survivesFormatCopies() {
        Format format = audio("251", 140_000, false, true);

        assertTrue(TrackSelectorUtil.isVb(format.buildUpon().setAverageBitrate(150_000).build()));
        assertTrue(TrackSelectorUtil.isVb(format.buildUpon().setLabel("label").build()));
        // Media3 carries the flags in the format's metadata: a copy with other metadata keeps them only if it keeps that
        assertTrue(TrackSelectorUtil.isVb(format.buildUpon().setMetadata(format.metadata).build()));
        assertTrue(TrackSelectorUtil.isVb(format.buildUpon().setMaxInputSize(1_000).build()));
    }

    @Test
    public void voiceBoostCopy_isNotEqualToTheOriginal() {
        Format original = audio("251", 140_000, false, false);
        Format voiceBoost = audio("251", 140_000, false, true);

        assertNotEquals(original, voiceBoost);
        assertNotEquals(original.hashCode(), voiceBoost.hashCode());
    }

    @Test
    public void trackName_marksOnlyVoiceBoost() {
        TrackSelectorUtil.setVoiceBoostMark("Voice boost");

        assertTrue(TrackSelectorUtil.buildTrackNameShort(audio("251", 140_000, false, true)).toString().endsWith(", Voice boost"));
        assertFalse(TrackSelectorUtil.buildTrackNameShort(audio("251", 140_000, false, false)).toString().contains("Voice boost"));
    }

    @Test
    public void trackName_skipsEmptyParts() {
        // No channels, sample rate or language: those parts are empty
        Format format = new Format.Builder().setId("251").setSampleMimeType(MimeTypes.AUDIO_OPUS).setCodecs("opus").setAverageBitrate(140_000).setMaxInputSize(Format.NO_VALUE).setChannelCount(Format.NO_VALUE).setSampleRate(Format.NO_VALUE).setSelectionFlags(0).setLanguage(null).build();

        assertEquals("0.14Mbps, opus", TrackSelectorUtil.buildTrackNameShort(format).toString());
    }

    @Test
    public void originalSpec_keepsTheOldFieldCount() {
        String spec = ExoFormatItem.from(track(audio("251", 140_000, false, false))).toString();

        // Older versions reject anything but 11 fields
        assertEquals(11, spec.split(",").length);
    }

    @Test
    public void voiceBoostSpec_roundTrips() {
        String spec = ExoFormatItem.from(track(audio("251", 140_000, false, true))).toString();

        assertEquals(12, spec.split(",").length);

        ExoFormatItem restored = ExoFormatItem.from(spec);

        assertNotNull(restored);
        assertTrue(TrackSelectorUtil.isVb(restored.getTrack().format));
        assertEquals(140_000, restored.getTrack().format.bitrate);
    }

    @Test
    public void legacySpecs_areUpgraded() {
        String noBitrate = "1,1,251,opus,-1,-1,-1.0,en,false";
        String noDrc = noBitrate + ",140000";
        String noVb = noDrc + ",true";

        ExoFormatItem fromNoBitrate = ExoFormatItem.from(noBitrate);
        ExoFormatItem fromNoDrc = ExoFormatItem.from(noDrc);
        ExoFormatItem fromNoVb = ExoFormatItem.from(noVb);

        assertNotNull(fromNoBitrate);
        assertEquals(-1, fromNoBitrate.getTrack().format.bitrate);
        assertNotNull(fromNoDrc);
        assertFalse(TrackSelectorUtil.isDrc(fromNoDrc.getTrack().format));
        assertNotNull(fromNoVb);
        assertTrue(TrackSelectorUtil.isDrc(fromNoVb.getTrack().format));
        assertFalse(TrackSelectorUtil.isVb(fromNoVb.getTrack().format));
    }

    @Test
    public void formatItems_differByVoiceBoost() {
        ExoFormatItem original = ExoFormatItem.from(track(audio("251", 140_000, false, false)));
        ExoFormatItem voiceBoost = ExoFormatItem.from(track(audio("251", 140_000, false, true)));

        assertNotEquals(original, voiceBoost);
    }

    private static AudioTrack track(Format format) {
        AudioTrack track = new AudioTrack(TrackSelectorManager.RENDERER_INDEX_AUDIO);
        track.format = format;
        return track;
    }

    private static Format audio(String id, int bitrate, boolean isDrc, boolean isVb) {
        return new Format.Builder().setId(id).setSampleMimeType(MimeTypes.AUDIO_OPUS).setCodecs("opus").setAverageBitrate(bitrate).setMaxInputSize(Format.NO_VALUE).setChannelCount(2).setSampleRate(48_000).setSelectionFlags(0).setLanguage("en").setMetadata(new androidx.media3.common.Metadata(new com.campsite1191.cove.smartyoutubetv2.sabr.parser.models.SabrFormatMetadata(null, null, 0, isDrc, isVb))).build();
    }
}
