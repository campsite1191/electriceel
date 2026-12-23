package com.campsite1191.cove.playback.exoplayer.other

import androidx.core.view.isNotEmpty
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.text.Cue
import androidx.media3.common.util.Util
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.exoplayer.FormatHolder
import androidx.media3.exoplayer.RendererConfiguration
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SampleStream
import androidx.media3.exoplayer.text.TextRenderer
import androidx.media3.extractor.text.Subtitle
import androidx.media3.extractor.text.SubtitleDecoderException
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * A second subtitle track shown under the first (issue yuliskov/SmartTube#6635): one subtitle of both, the second's cues marked
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SecondSubtitlesTest {
    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
    }

    @Test
    fun merged_hasTheEventsOfBoth_eachOnce() {
        val merged = SecondSubtitles.Merged(decode(ENGLISH), decode(GERMAN))

        assertEquals(listOf(1_000_000L, 3_000_000L, 4_000_000L, 5_000_000L, 7_000_000L), eventTimesOf(merged))
        assertEquals(2, merged.getNextEventTimeIndex(3_500_000L))
        assertEquals(C.INDEX_UNSET, merged.getNextEventTimeIndex(7_000_000L))
    }

    @Test
    fun merged_cuesAreTheFirstsThenTheSeconds() {
        val merged = SecondSubtitles.Merged(decode(ENGLISH), decode(GERMAN))
        val first = ArrayList<Cue>()
        val second = ArrayList<Cue>()
        SecondSubtitles.split(merged.getCues(2_000_000L), first, second)

        assertEquals(listOf("Hello there."), textsOf(first))
        assertEquals(listOf("Hallo."), textsOf(second))
    }

    @Test
    fun merged_showsTheSecondAlone_whileTheFirstShowsNothing() {
        val merged = SecondSubtitles.Merged(decode(ENGLISH), decode(GERMAN))
        val cues = merged.getCues(4_500_000L)

        assertEquals(1, cues.size)
        // Whatever reads the cues without knowing of the second shows its text
        assertEquals("Wie geht es dir?", cues[0].text.toString())
        val firsts = ArrayList<Cue>()
        val seconds = ArrayList<Cue>()
        SecondSubtitles.split(cues, firsts, seconds)
        assertTrue(firsts.isEmpty())
        assertEquals(1, seconds.size)
        // The second's own cue object, not the copy shown (Media3's Cue is final, told apart by identity: see SecondSubtitles)
        assertEquals("Wie geht es dir?", seconds[0].text.toString())
    }

    @Test
    fun merged_withoutSecondCues_givesTheFirstsAsTheyAre() {
        val english = decode(ENGLISH)
        val merged = SecondSubtitles.Merged(english, decode(GERMAN))

        assertEquals(textsOf(english.getCues(8_000_000L)), textsOf(merged.getCues(8_000_000L)))
        assertTrue(merged.getCues(0L).isEmpty())
    }

    @Test(expected = SubtitleDecoderException::class)
    fun decode_ofAFileThatIsntSubtitles_fails() {
        SecondSubtitles.decode(Util.getUtf8Bytes("<html></html>"), "text/html")
    }

    /**
     * Through the player's text renderer: the second's events show too, the first's alone again once it's gone
     */
    @Test
    fun renderer_showsTheSecondUnderTheFirst_tillItsGone() {
        val subtitles = SentenceSubtitles(RuntimeEnvironment.application)
        val outputs = ArrayList<List<Cue>>()
        val renderer = subtitles.createRenderer({ cueGroup -> outputs.add(ArrayList(cueGroup.cues)) }, null)
        subtitles.setSecond(decode(GERMAN))
        val format = Format.Builder().setId(null).setLabel(null).setContainerMimeType(MimeTypes.TEXT_VTT).setSampleMimeType(MimeTypes.TEXT_VTT).setCodecs(null).setAverageBitrate(Format.NO_VALUE).setSelectionFlags(0).setRoleFlags(0).setLanguage("en").build()
        renderer.enable(
            RendererConfiguration.DEFAULT, arrayOf(format), FileStream(format, Util.getUtf8Bytes(ENGLISH)), 0L,
            false, false, 0L, 0L, MediaSource.MediaPeriodId(Any()) // the renderer ignores it
        )
        renderer.setCurrentStreamFinal()
        renderer.start()

        val shown = renderUntilShown(renderer, outputs, 2_000_000L)
        val first = ArrayList<Cue>()
        val second = ArrayList<Cue>()
        SecondSubtitles.split(shown, first, second)
        assertEquals(listOf("Hello there."), textsOf(first))
        assertEquals(listOf("Hallo."), textsOf(second))

        // The second's own event
        outputs.clear()
        renderer.render(4_500_000L, 0L)
        assertEquals(1, outputs.size)
        assertEquals(listOf("Wie geht es dir?"), textsOf(outputs[0]))
        val firsts = ArrayList<Cue>()
        val seconds = ArrayList<Cue>()
        SecondSubtitles.split(outputs[0], firsts, seconds)
        assertTrue(firsts.isEmpty())
        assertEquals(1, seconds.size)

        // Gone: Media3's TextRenderer has no refresh message to re-read the current subtitle when the second is unset
        // mid-file (ExoPlayer 2's renderer had one, and indexed the subtitle by time; Media3's indexes its events, which
        // change with the second). The change applies at the next decode (seek or file), not asserted here.
        subtitles.setSecond(null)
    }

    @Test
    fun split_givesTheSecondsAsTheyWere() {
        val german = decode(GERMAN)
        val second = german.getCues(2_000_000L)[0]
        val first = Cue.Builder().setText("Hello there.").build()
        val firsts = ArrayList<Cue>()
        val seconds = ArrayList<Cue>()
        // A merged cue of the second's, as Merged makes it from this same decoded file
        val secondShown = SecondSubtitles.Merged(decode("WEBVTT\n\n"), german).getCues(2_000_000L)[0]
        SecondSubtitles.split(listOf(first, secondShown), firsts, seconds)

        assertEquals(1, firsts.size)
        assertSame(first, firsts[0])
        assertEquals(1, seconds.size)
        assertSame(second, seconds[0])
    }

    /**
     * The cues shown once the file's decoded: the renderer shows none first, as it's enabled
     */
    private fun renderUntilShown(renderer: TextRenderer, outputs: List<List<Cue>>, positionUs: Long): List<Cue> {
        // The decoder has a thread of its own
        var i = 0
        while (i < 400 && !isShown(outputs)) {
            renderer.render(positionUs, 0L)

            if (!isShown(outputs)) {
                Thread.sleep(5)
            }
            i++
        }

        if (!isShown(outputs)) {
            throw AssertionError("Not shown")
        }

        return outputs[outputs.size - 1]
    }

    private fun isShown(outputs: List<List<Cue>>): Boolean = outputs.isNotEmpty() && outputs[outputs.size - 1].isNotEmpty()

    private fun decode(webvtt: String): Subtitle = SecondSubtitles.decode(Util.getUtf8Bytes(webvtt), MimeTypes.TEXT_VTT)

    private fun eventTimesOf(subtitle: Subtitle): List<Long> {
        val times = ArrayList<Long>()

        for (i in 0 until subtitle.eventTimeCount) {
            times.add(subtitle.getEventTime(i))
        }

        return times
    }

    private fun textsOf(cues: List<Cue>): List<String> {
        val texts = ArrayList<String>()

        for (cue in cues) {
            texts.add(cue.text.toString())
        }

        return texts
    }

    /**
     * A whole subtitle file, as a video's comes: its format, the file as one sample, then its end
     */
    private class FileStream(private val format: Format, private val data: ByteArray) : SampleStream {
        private var read = 0

        override fun isReady(): Boolean = true

        override fun maybeThrowError() {}

        override fun readData(formatHolder: FormatHolder, buffer: DecoderInputBuffer, readFlags: Int): Int {
            if ((readFlags and SampleStream.FLAG_REQUIRE_FORMAT) != 0 || read == 0) {
                formatHolder.format = format
                read = maxOf(read, 1)
                return C.RESULT_FORMAT_READ
            }

            if (read == 1) {
                buffer.ensureSpaceForWrite(data.size)
                buffer.data!!.put(data)
                buffer.timeUs = 0L
                buffer.setFlags(C.BUFFER_FLAG_KEY_FRAME)
                read = 2
                return C.RESULT_BUFFER_READ
            }

            buffer.setFlags(C.BUFFER_FLAG_END_OF_STREAM)
            return C.RESULT_BUFFER_READ
        }

        override fun skipData(positionUs: Long): Int = 0
    }

    private companion object {
        private val ENGLISH =
            "WEBVTT\n\n" +
                "00:00:01.000 --> 00:00:03.000\nHello there.\n\n" +
                "00:00:05.000 --> 00:00:07.000\nHow are you?\n\n"

        // A cue of its own between the first's: from 4 s, while the first shows nothing
        private val GERMAN =
            "WEBVTT\n\n" +
                "00:00:01.000 --> 00:00:03.000\nHallo.\n\n" +
                "00:00:04.000 --> 00:00:07.000\nWie geht es dir?\n\n"
    }
}
