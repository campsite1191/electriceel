package com.campsite1191.cove.playback.exoplayer.selector

import android.os.Parcel

import androidx.media3.common.Format
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import com.campsite1191.cove.media.sabr.parser.models.SabrFormatMetadata
import com.campsite1191.cove.playback.exoplayer.selector.track.AudioTrack

import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VoiceBoostFormatTest {
    @After
    fun tearDown() {
        TrackSelectorUtil.setVoiceBoostMark(null)
    }

    @Test
    fun isVb_readsTheFormatField() {
        assertTrue(TrackSelectorUtil.isVb(audio("251", 140_000, false, true)))
        assertFalse(TrackSelectorUtil.isVb(audio("251", 140_000, false, false)))
        assertFalse(TrackSelectorUtil.isVb(null))
    }

    @Test
    fun isVb_readsTheMpdIdSuffix() {
        assertTrue(TrackSelectorUtil.isVb(audio("251-vb", 140_000, false, false)))
    }

    @Test
    fun mpdIdOfDrcVoiceBoost_isBothDrcAndVoiceBoost() {
        val format = audio("251-vb-drc", 140_000, false, false)

        assertTrue(TrackSelectorUtil.isDrc(format))
        assertTrue(TrackSelectorUtil.isVb(format))
    }

    @Test
    fun isVb_survivesFormatCopies() {
        val format = audio("251", 140_000, false, true)

        assertTrue(TrackSelectorUtil.isVb(format.buildUpon().setAverageBitrate(150_000).build()))
        assertTrue(TrackSelectorUtil.isVb(format.buildUpon().setLabel("label").build()))
        // Media3 carries the flags in the format's metadata: a copy with other metadata keeps them only if it keeps that
        assertTrue(TrackSelectorUtil.isVb(format.buildUpon().setMetadata(format.metadata).build()))
        assertTrue(TrackSelectorUtil.isVb(format.buildUpon().setMaxInputSize(1_000).build()))
    }

    @Test
    fun voiceBoostCopy_isNotEqualToTheOriginal() {
        val original = audio("251", 140_000, false, false)
        val voiceBoost = audio("251", 140_000, false, true)

        assertNotEquals(original, voiceBoost)
        assertNotEquals(original.hashCode(), voiceBoost.hashCode())
    }

    @Test
    fun trackName_marksOnlyVoiceBoost() {
        TrackSelectorUtil.setVoiceBoostMark("Voice boost")

        assertTrue(TrackSelectorUtil.buildTrackNameShort(audio("251", 140_000, false, true)).toString().endsWith(", Voice boost"))
        assertFalse(TrackSelectorUtil.buildTrackNameShort(audio("251", 140_000, false, false)).toString().contains("Voice boost"))
    }

    @Test
    fun trackName_skipsEmptyParts() {
        // No channels, sample rate or language: those parts are empty
        val format = Format.Builder().setId("251").setSampleMimeType(MimeTypes.AUDIO_OPUS).setCodecs("opus")
            .setAverageBitrate(140_000).setMaxInputSize(Format.NO_VALUE).setChannelCount(Format.NO_VALUE)
            .setSampleRate(Format.NO_VALUE).setSelectionFlags(0).setLanguage(null).build()

        assertEquals("0.14Mbps, opus", TrackSelectorUtil.buildTrackNameShort(format).toString())
    }

    @Test
    fun originalSpec_keepsTheOldFieldCount() {
        val spec = ExoFormatItem.from(track(audio("251", 140_000, false, false)))!!.toString()

        // Older versions accept only 11 fields
        assertEquals(11, spec.split(",").size)
    }

    @Test
    fun voiceBoostSpec_roundTrips() {
        val spec = ExoFormatItem.from(track(audio("251", 140_000, false, true)))!!.toString()

        assertEquals(12, spec.split(",").size)

        val restored = ExoFormatItem.from(spec)

        assertNotNull(restored)
        assertTrue(TrackSelectorUtil.isVb(restored!!.track!!.format))
        assertEquals(140_000, restored.track!!.format!!.bitrate)
    }

    @Test
    fun legacySpecs_areUpgraded() {
        val noBitrate = "1,1,251,opus,-1,-1,-1.0,en,false"
        val noDrc = "$noBitrate,140000"
        val noVb = "$noDrc,true"

        val fromNoBitrate = ExoFormatItem.from(noBitrate)
        val fromNoDrc = ExoFormatItem.from(noDrc)
        val fromNoVb = ExoFormatItem.from(noVb)

        assertNotNull(fromNoBitrate)
        assertEquals(-1, fromNoBitrate!!.track!!.format!!.bitrate)
        assertNotNull(fromNoDrc)
        assertFalse(TrackSelectorUtil.isDrc(fromNoDrc!!.track!!.format))
        assertNotNull(fromNoVb)
        assertTrue(TrackSelectorUtil.isDrc(fromNoVb!!.track!!.format))
        assertFalse(TrackSelectorUtil.isVb(fromNoVb.track!!.format))
    }

    @Test
    fun formatItems_differByVoiceBoost() {
        val original = ExoFormatItem.from(track(audio("251", 140_000, false, false)))
        val voiceBoost = ExoFormatItem.from(track(audio("251", 140_000, false, true)))

        assertNotEquals(original, voiceBoost)
    }

    private fun track(format: Format): AudioTrack {
        val track = AudioTrack(TrackSelectorManager.RENDERER_INDEX_AUDIO)
        track.format = format
        return track
    }

    private fun audio(id: String, bitrate: Int, isDrc: Boolean, isVb: Boolean): Format =
        Format.Builder().setId(id).setSampleMimeType(MimeTypes.AUDIO_OPUS).setCodecs("opus").setAverageBitrate(bitrate)
            .setMaxInputSize(Format.NO_VALUE).setChannelCount(2).setSampleRate(48_000).setSelectionFlags(0).setLanguage("en")
            .setMetadata(Metadata(SabrFormatMetadata(null, null, 0L, isDrc, isVb))).build()
}
