package com.campsite1191.cove.playback.exoplayer.selector

import android.net.Uri
import androidx.media3.common.Format
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.campsite1191.cove.media.sabr.parser.models.SabrFormatMetadata
import com.campsite1191.cove.playback.exoplayer.errors.TrackErrorFixer
import com.campsite1191.cove.playback.exoplayer.selector.track.MediaTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * SABR copies of an itag share the id: original, DRC and voice boost differ only by their flags.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VoiceBoostSelectionTest {
    private lateinit var manager: TrackSelectorManager

    @Before
    fun setUp() {
        manager = TrackSelectorManager(RuntimeEnvironment.getApplication())
    }

    @Test
    fun originalOrigin_skipsVoiceBoostListedFirst() {
        assertSame(OPUS, select(saved("251", "opus", 140_000, false, false), OPUS_VB, OPUS))
    }

    @Test
    fun originalOrigin_skipsVoiceBoostListedLast() {
        assertSame(OPUS, select(saved("251", "opus", 140_000, false, false), OPUS, OPUS_VB))
    }

    @Test
    fun voiceBoostOrigin_keepsVoiceBoost() {
        // Same id and bitrate as the original: only the flag tells them apart
        assertSame(OPUS_VB, select(saved("251", "opus", 140_000, false, true), OPUS, OPUS_VB))
    }

    @Test
    fun originalOrigin_takesAnotherCodecOverVoiceBoost() {
        // The only aac in bounds is voice boost, the opus original is above the origin's bitrate
        val aacVoiceBoost = audio("140", MimeTypes.AUDIO_AAC, "mp4a.40.2", 130_000, false, true)
        val opus = audio("251", MimeTypes.AUDIO_OPUS, "opus", 140_000, false, false)

        assertSame(opus, select(saved("140", "mp4a.40.2", 130_000, false, false), aacVoiceBoost, opus))
    }

    @Test
    fun originalOrigin_skipsDrcCopyWithTheSameBitrate() {
        assertSame(OPUS, select(saved("251", "opus", 140_000, false, false), OPUS_DRC, OPUS))
    }

    @Test
    fun fallback_prefersTheOriginalOverVoiceBoost() {
        // Everything is above the origin's bitrate, so the "muted audio" fallback is used
        val voiceBoost = audio("251", MimeTypes.AUDIO_OPUS, "opus", 160_000, false, true)
        val original = audio("251", MimeTypes.AUDIO_OPUS, "opus", 150_000, false, false)

        assertSame(original, select(saved("249", "opus", 50_000, false, false), voiceBoost, original))
    }

    @Test
    fun fallback_usesVoiceBoostWhenNothingElseIsPlayable() {
        val voiceBoost = audio("251", MimeTypes.AUDIO_OPUS, "opus", 160_000, false, true)

        assertSame(voiceBoost, select(saved("249", "opus", 50_000, false, false), voiceBoost))
    }

    @Test
    fun mergedSource_keepsBothCopies() {
        manager.setMergedSource(true)
        val voiceBoost = audio("140", MimeTypes.AUDIO_AAC, "mp4a.40.2", 130_000, false, true)
        val original = audio("140", MimeTypes.AUDIO_AAC, "mp4a.40.2", 130_000, false, false)

        assertSame(original, select(saved("140", "mp4a.40.2", 130_000, false, false), voiceBoost, original))

        val tracks = manager.getAudioTracks()!!
        assertEquals(3, tracks.size) // auto + both copies
    }

    @Test
    fun codecErrorFallback_skipsVoiceBoost() {
        manager.setTrackSelector(DefaultTrackSelector(RuntimeEnvironment.getApplication()))
        val opus = audio("251", MimeTypes.AUDIO_OPUS, "opus", 200_000, false, false)
        val aacVoiceBoost = audio("140", MimeTypes.AUDIO_AAC, "mp4a.40.2", 131_000, false, true)
        val aac = audio("140", MimeTypes.AUDIO_AAC, "mp4a.40.2", 130_000, false, false)

        assertSame(opus, select(saved("251", "opus", 200_000, false, false), opus, aacVoiceBoost, aac))

        val fixer = TrackErrorFixer(manager)
        // A live stream's segment not there: another codec (a regular video's 503 isn't one, every format fails it)
        val isFixed = fixer.fixError(
            InvalidResponseCodeException(
                404,
                null,
                null,
                emptyMap(),
                DataSpec(Uri.parse("https://example.com/videoplayback/mime/audio")),
                byteArrayOf()
            ),
            TrackErrorFixer.TRACK_AUDIO
        )

        assertTrue(isFixed)
        val selected = manager.getSelectedTrack(TrackSelectorManager.RENDERER_INDEX_AUDIO)!!
        assertSame(aac, selected.format)
        assertFalse(TrackSelectorUtil.isVb(selected.format))
    }

    private fun select(origin: MediaTrack, vararg formats: Format): Format {
        manager.selectTrack(origin)
        val groups = TrackGroupArray(TrackGroup(*formats))

        val selection = manager.onSelectAudioTrack(groups, DefaultTrackSelector.Parameters.DEFAULT)

        assertNotNull(selection)
        return selection!!.second.format!!
    }

    companion object {
        private val OPUS = opus(false, false)
        private val OPUS_DRC = opus(true, false)
        private val OPUS_VB = opus(false, true)

        /**
         * Fake format restored from the saved preferences
         */
        private fun saved(id: String, codecs: String, bitrate: Int, isDrc: Boolean, isVb: Boolean): MediaTrack =
            ExoFormatItem.from(
                FormatItem.TYPE_AUDIO,
                TrackSelectorManager.RENDERER_INDEX_AUDIO,
                id,
                codecs,
                -1, -1, -1f,
                "en",
                false,
                bitrate,
                isDrc,
                isVb
            )?.track!!

        private fun opus(isDrc: Boolean, isVb: Boolean): Format =
            audio("251", MimeTypes.AUDIO_OPUS, "opus", 140_000, isDrc, isVb)

        private fun audio(id: String, mimeType: String, codecs: String, bitrate: Int, isDrc: Boolean, isVb: Boolean): Format =
            Format.Builder()
                .setId(id)
                .setSampleMimeType(mimeType)
                .setCodecs(codecs)
                .setAverageBitrate(bitrate)
                .setMaxInputSize(Format.NO_VALUE)
                .setChannelCount(2)
                .setSampleRate(48_000)
                .setSelectionFlags(0)
                .setLanguage("en")
                .setMetadata(Metadata(SabrFormatMetadata(null, null, 0L, isDrc, isVb)))
                .build()
    }
}
