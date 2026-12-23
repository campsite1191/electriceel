package com.campsite1191.cove.playback.exoplayer.selector.track

import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The audio selection policy within one language (see AudioTrack#compareByPolicy): Atmos/JOC over 8 over 6
 * over stereo channels, then strict highest bitrate, then codec tie-break (EC3 over AC3 over Opus over MP4A).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AudioTrackPolicyTest {
    @Test
    fun channelTierBeatsBitrate() {
        assertAbove(
            audio("251", MimeTypes.AUDIO_OPUS, "opus", 128_000, 8),
            audio("328", "audio/eac3", "ec-3", 384_000, 6)
        )
        assertAbove(
            audio("328", "audio/eac3", "ec-3", 384_000, 6),
            audio("251", MimeTypes.AUDIO_OPUS, "opus", 300_000, 2)
        )
    }

    @Test
    fun atmosJocBeatsChannelBeds() {
        assertAbove(
            audio("383", MimeTypes.AUDIO_E_AC3_JOC, "ec-3", 128_000, 6),
            audio("251", MimeTypes.AUDIO_OPUS, "opus", 256_000, 8)
        )
    }

    @Test
    fun bitrateWithinChannelTier() {
        assertAbove(
            audio("328", "audio/eac3", "ec-3", 384_000, 6),
            audio("251", MimeTypes.AUDIO_OPUS, "opus", 256_000, 6)
        )
        assertAbove(
            audio("251", MimeTypes.AUDIO_OPUS, "opus", 360_000, 6),
            audio("328", "audio/eac3", "ec-3", 128_000, 6)
        )
        assertAbove(
            audio("251", MimeTypes.AUDIO_OPUS, "opus", 160_000, 2),
            audio("140", MimeTypes.AUDIO_AAC, "mp4a.40.2", 128_000, 2)
        )
    }

    @Test
    fun exactBitrateTie_codecRankDecides() {
        assertAbove(
            audio("328", "audio/eac3", "ec-3", 192_000, 6),
            audio("380", "audio/ac3", "ac-3", 192_000, 6)
        )
        assertAbove(
            audio("380", "audio/ac3", "ac-3", 160_000, 2),
            audio("251", MimeTypes.AUDIO_OPUS, "opus", 160_000, 2)
        )
        assertAbove(
            audio("251", MimeTypes.AUDIO_OPUS, "opus", 128_000, 2),
            audio("140", MimeTypes.AUDIO_AAC, "mp4a.40.2", 128_000, 2)
        )
    }

    @Test
    fun unknownChannelsCountAsStereo() {
        assertAbove(
            audio("328", "audio/eac3", "ec-3", 128_000, 6),
            audio("251", MimeTypes.AUDIO_OPUS, "opus", 500_000, Format.NO_VALUE)
        )
    }

    private fun assertAbove(above: Format, below: Format) {
        assertTrue(AudioTrack.compareByPolicy(track(above), track(below)) > 0)
        assertTrue(AudioTrack.compareByPolicy(track(below), track(above)) < 0)
    }

    private fun track(format: Format): MediaTrack {
        val track = AudioTrack(1)
        track.format = format

        return track
    }

    private fun audio(id: String, mimeType: String, codecs: String, bitrate: Int, channels: Int): Format = Format.Builder().setId(id).setSampleMimeType(mimeType).setCodecs(codecs).setAverageBitrate(bitrate).setMaxInputSize(Format.NO_VALUE).setChannelCount(channels).setSampleRate(48_000).setSelectionFlags(0).setLanguage(null).build()
}
