package com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.track;

import com.google.android.exoplayer2.Format;
import com.google.android.exoplayer2.util.MimeTypes;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertTrue;

/**
 * The audio selection policy within one language (see AudioTrack#compareByPolicy): Atmos/JOC over 8 over 6
 * over stereo channels, then strict highest bitrate, then codec tie-break (EC3 over AC3 over Opus over MP4A).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class AudioTrackPolicyTest {
    @Test
    public void channelTierBeatsBitrate() {
        assertAbove(
                audio("251", MimeTypes.AUDIO_OPUS, "opus", 128_000, 8),
                audio("328", "audio/eac3", "ec-3", 384_000, 6));
        assertAbove(
                audio("328", "audio/eac3", "ec-3", 384_000, 6),
                audio("251", MimeTypes.AUDIO_OPUS, "opus", 300_000, 2));
    }

    @Test
    public void atmosJocBeatsChannelBeds() {
        assertAbove(
                audio("383", MimeTypes.AUDIO_E_AC3_JOC, "ec-3", 128_000, 6),
                audio("251", MimeTypes.AUDIO_OPUS, "opus", 256_000, 8));
    }

    @Test
    public void bitrateWithinChannelTier() {
        assertAbove(
                audio("328", "audio/eac3", "ec-3", 384_000, 6),
                audio("251", MimeTypes.AUDIO_OPUS, "opus", 256_000, 6));
        assertAbove(
                audio("251", MimeTypes.AUDIO_OPUS, "opus", 360_000, 6),
                audio("328", "audio/eac3", "ec-3", 128_000, 6));
        assertAbove(
                audio("251", MimeTypes.AUDIO_OPUS, "opus", 160_000, 2),
                audio("140", MimeTypes.AUDIO_AAC, "mp4a.40.2", 128_000, 2));
    }

    @Test
    public void exactBitrateTie_codecRankDecides() {
        assertAbove(
                audio("328", "audio/eac3", "ec-3", 192_000, 6),
                audio("380", "audio/ac3", "ac-3", 192_000, 6));
        assertAbove(
                audio("380", "audio/ac3", "ac-3", 160_000, 2),
                audio("251", MimeTypes.AUDIO_OPUS, "opus", 160_000, 2));
        assertAbove(
                audio("251", MimeTypes.AUDIO_OPUS, "opus", 128_000, 2),
                audio("140", MimeTypes.AUDIO_AAC, "mp4a.40.2", 128_000, 2));
    }

    @Test
    public void unknownChannelsCountAsStereo() {
        assertAbove(
                audio("328", "audio/eac3", "ec-3", 128_000, 6),
                audio("251", MimeTypes.AUDIO_OPUS, "opus", 500_000, Format.NO_VALUE));
    }

    private static void assertAbove(final Format above, final Format below) {
        assertTrue(AudioTrack.compareByPolicy(track(above), track(below)) > 0);
        assertTrue(AudioTrack.compareByPolicy(track(below), track(above)) < 0);
    }

    private static MediaTrack track(final Format format) {
        final var track = new AudioTrack(1);
        track.format = format;

        return track;
    }

    private static Format audio(final String id, final String mimeType, final String codecs, final int bitrate, final int channels) {
        return Format.createAudioSampleFormat(id, mimeType, codecs, bitrate, Format.NO_VALUE,
                channels, 48_000, null, null, 0, null);
    }
}
