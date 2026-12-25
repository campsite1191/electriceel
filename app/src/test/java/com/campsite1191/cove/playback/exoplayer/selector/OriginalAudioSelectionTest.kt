package com.campsite1191.cove.playback.exoplayer.selector

import androidx.media3.common.Format
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.media.sabr.parser.models.SabrFormatMetadata
import com.campsite1191.cove.playback.exoplayer.selector.track.MediaTrack
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Audio language "Original" (saved as "") has to find the original among the dubs, even when no track is labelled original.
 * Every format here has the same bitrate, so without the language filter the first group wins.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class OriginalAudioSelectionTest {
    private lateinit var manager: TrackSelectorManager

    @Before
    fun setUp() {
        manager = TrackSelectorManager(RuntimeEnvironment.getApplication())
        PlayerDataEntryPoint.from(RuntimeEnvironment.getApplication()).applyAudioLanguage("")
    }

    @Test
    fun labelledOriginal_beatsAutoDubs() {
        val original = audio("en (original)")

        assertSame(original, select(audio("pt (dubbed-auto)"), audio("de (dubbed-auto)"), original))
    }

    @Test
    fun unlabelledOriginal_beatsAutoDubs() {
        // E.g. a url xtags with a lang but no acont
        val original = audio("en")

        assertSame(original, select(audio("pt (dubbed-auto)"), audio("de (dubbed-auto)"), original))
    }

    @Test
    fun unlabelledOriginal_beatsDubs() {
        val original = audio("en")

        assertSame(original, select(audio("fr (dubbed)"), audio("de (dubbed-auto)"), original))
    }

    @Test
    fun originalLabelledDubbed_beatsAutoDubs() {
        // An audio track id without the original id (.4) is labelled dubbed
        val original = audio("en (dubbed)")

        assertSame(original, select(audio("pt (dubbed-auto)"), audio("de (dubbed-auto)"), original))
    }

    @Test
    fun onlyAutoDubs_selectsOneOfThem() {
        val first = audio("pt (dubbed-auto)")

        assertSame(first, select(first, audio("de (dubbed-auto)"), audio("fr (dubbed-auto)")))
    }

    private fun select(vararg formats: Format): Format? {
        manager.selectTrack(savedOriginal())

        // One group per language
        val groups = formats.map { TrackGroup(it) }.toTypedArray()

        val selection = manager.onSelectAudioTrack(TrackGroupArray(*groups), DefaultTrackSelector.Parameters.DEFAULT)

        assertNotNull(selection)
        return selection!!.second.format
    }

    /**
     * Fake format restored from the saved preferences
     */
    private fun savedOriginal(): MediaTrack {
        val track = ExoFormatItem.from(
            FormatItem.TYPE_AUDIO, TrackSelectorManager.RENDERER_INDEX_AUDIO, "251", "opus",
            -1, -1, -1f, "en", false, 140_000, false, false
        )!!.track!!
        track.isSaved = true
        return track
    }

    private fun audio(language: String): Format = Format.Builder().setId("251").setSampleMimeType(MimeTypes.AUDIO_OPUS)
        .setCodecs("opus").setAverageBitrate(140_000).setMaxInputSize(Format.NO_VALUE).setChannelCount(2).setSampleRate(48_000)
        .setSelectionFlags(0).setLanguage(language).setMetadata(Metadata(SabrFormatMetadata(null, null, 0L, false, false))).build()
}
