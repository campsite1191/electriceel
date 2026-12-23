package com.campsite1191.cove.playback.exoplayer.selector

import androidx.media3.common.Format
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.campsite1191.cove.manager.AppDataSourceManager
import com.campsite1191.cove.media.sabr.parser.models.SabrFormatMetadata
import com.campsite1191.cove.playback.exoplayer.selector.track.MediaTrack

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame

/**
 * A DRC or voice boost copy chosen, a video without it: the original of the same itag, whatever its bitrate (#57)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AudioCopyFallbackTest {
    @Test
    fun drcOrigin_takesTheOriginalOfTheItag() {
        assertSame(OPUS_251, select(saved("251", 130_000, true, false), OPUS_249, OPUS_250, OPUS_251))
    }

    @Test
    fun drcOrigin_takesTheOriginalOfTheItagListedFirst() {
        assertSame(OPUS_251, select(saved("251", 130_000, true, false), OPUS_251, OPUS_250, OPUS_249))
    }

    @Test
    fun voiceBoostOrigin_takesTheOriginalOfTheItag() {
        assertSame(OPUS_251, select(saved("251", 130_000, false, true), OPUS_249, OPUS_250, OPUS_251))
    }

    @Test
    fun drcOrigin_keepsDrcWhenTheVideoHasIt() {
        val drc = audio("251", MimeTypes.AUDIO_OPUS, "opus", 160_000, true, false)

        assertSame(drc, select(saved("251", 130_000, true, false), OPUS_251, drc, OPUS_250))
        assertSame(drc, select(saved("251", 130_000, true, false), drc, OPUS_251, OPUS_250))
    }

    @Test
    fun drcOrigin_skipsVoiceBoostOfTheItag() {
        val voiceBoost = audio("251", MimeTypes.AUDIO_OPUS, "opus", 160_000, false, true)

        assertSame(OPUS_251, select(saved("251", 130_000, true, false), voiceBoost, OPUS_251, OPUS_250))
    }

    /**
     * The MPD builder marks the copies in the id, e.g. "251-drc"
     */
    @Test
    fun mpdDrcOrigin_takesTheOriginalOfTheItag() {
        assertSame(OPUS_251, select(saved("251-drc", 130_000, true, false), OPUS_249, OPUS_250, OPUS_251))
    }

    @Test
    fun mpdVoiceBoostOrigin_takesTheOriginalOfTheItag() {
        assertSame(OPUS_251, select(saved("251-vb", 130_000, false, true), OPUS_249, OPUS_250, OPUS_251))
    }

    @Test
    fun mpdDrcOrigin_keepsDrcWhenTheVideoHasIt() {
        val drc = audio("251-drc", MimeTypes.AUDIO_OPUS, "opus", 160_000, false, false)

        assertSame(drc, select(saved("251-drc", 130_000, true, false), OPUS_251, drc, OPUS_250))
    }

    @Test
    fun settingsDrcFormat_takesTheOriginalOfTheItag() {
        assertSame(OPUS_251_HIGH, select(settingsFormat("251", true, false).track!!, OPUS_249, OPUS_250, OPUS_251_HIGH))
    }

    @Test
    fun settingsVoiceBoostFormat_takesTheOriginalOfTheItag() {
        assertSame(OPUS_251_HIGH, select(settingsFormat("251", false, true).track!!, OPUS_249, OPUS_250, OPUS_251_HIGH))
    }

    /**
     * A new player for every video
     */
    private fun select(origin: MediaTrack, vararg formats: Format): Format {
        val manager = TrackSelectorManager(RuntimeEnvironment.getApplication())
        manager.selectTrack(origin)
        val groups = TrackGroupArray(TrackGroup(*formats))

        val selection = manager.onSelectAudioTrack(groups, DefaultTrackSelector.Parameters.DEFAULT)

        assertNotNull(selection)
        return selection!!.second.format!!
    }

    private fun settingsFormat(iTag: String, isDrc: Boolean, isVb: Boolean): FormatItem {
        for (format in AppDataSourceManager.instance().getAudioFormats()) {
            val formatItem = format!!
            val item = formatItem.track!!.format!!
            if (iTag == item.id && TrackSelectorUtil.isDrc(item) == isDrc && TrackSelectorUtil.isVb(item) == isVb) {
                return formatItem
            }
        }

        throw AssertionError("No such format in the settings: $iTag")
    }

    /**
     * Fake format restored from the saved preferences
     */
    private fun saved(id: String, bitrate: Int, isDrc: Boolean, isVb: Boolean): MediaTrack =
        ExoFormatItem.from(FormatItem.TYPE_AUDIO, TrackSelectorManager.RENDERER_INDEX_AUDIO, id, "opus",
            -1, -1, -1f, "en", false, bitrate, isDrc, isVb)!!.track!!

    private companion object {
        // The bitrate of an itag differs between the videos
        val OPUS_249: Format = audio("249", MimeTypes.AUDIO_OPUS, "opus", 50_000, false, false)
        val OPUS_250: Format = audio("250", MimeTypes.AUDIO_OPUS, "opus", 70_000, false, false)
        val OPUS_251: Format = audio("251", MimeTypes.AUDIO_OPUS, "opus", 160_000, false, false)
        // Above the bitrate of the settings format (160 kbps)
        val OPUS_251_HIGH: Format = audio("251", MimeTypes.AUDIO_OPUS, "opus", 180_000, false, false)

        fun audio(id: String, mimeType: String, codecs: String, bitrate: Int, isDrc: Boolean, isVb: Boolean): Format =
            Format.Builder().setId(id).setSampleMimeType(mimeType).setCodecs(codecs).setAverageBitrate(bitrate)
                .setMaxInputSize(Format.NO_VALUE).setChannelCount(2).setSampleRate(48_000).setSelectionFlags(0)
                .setLanguage("en").setMetadata(Metadata(SabrFormatMetadata(null, null, 0L, isDrc, isVb))).build()
    }
}
