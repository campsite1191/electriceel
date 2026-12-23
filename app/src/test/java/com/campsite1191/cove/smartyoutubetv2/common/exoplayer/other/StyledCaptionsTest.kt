package com.campsite1191.cove.playback.exoplayer.other

import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.text.Cue
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.text.SubtitleDecoderFactory
import androidx.media3.extractor.text.Subtitle
import androidx.media3.extractor.text.SubtitleDecoder
import androidx.media3.extractor.text.SubtitleInputBuffer
import androidx.media3.extractor.text.SubtitleOutputBuffer
import com.campsite1191.cove.util.helpers.Helpers
import java.util.Collections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Captions in the colors, italics and places their author gave them (issue #95). The cues are YouTube's, as it served them on
 * 2026-11-19 (as served then).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class StyledCaptionsTest {

    @Test
    fun filesWithColorsItalicsOrTopLines_areStyled() {
        assertTrue(StyledCaptions.isStyled(decode(STYLED)))
        assertTrue(StyledCaptions.isStyled(decode(TOP)))
    }

    @Test
    fun plainAutomaticAndLiveCaptions_aren_tStyled() {
        assertFalse(StyledCaptions.isStyled(decode(PLAIN)))
        assertFalse(StyledCaptions.isStyled(decode(AUTOMATIC)))
        assertFalse(StyledCaptions.isStyled(decode(LIVE)))
    }

    @Test
    fun styledCue_keepsItsColorsAndItalics_inTheMiddleAtTheBottom() {
        val subtitle = decode(STYLED)
        val cues = subtitle.getCues(24_000_000)
        assertTrue(StyledCaptions.containsStyled(cues))

        val placed = StyledCaptions.place(cues)

        assertEquals(1, placed.size)
        val cue = placed[0]
        assertEquals("-Hello, hello!\n -Hello!", cue.text.toString())
        val cueText = cue.text as Spanned
        assertEquals(1, cueText.getSpans(0, cueText.length, ForegroundColorSpan::class.java).size)
        // Not where YouTube's WebVTT says (position:22%, size:44%): its own player shows it in the middle
        assertEquals(Cue.DIMEN_UNSET.toDouble(), cue.line.toDouble(), 0.0)
        assertEquals(Cue.DIMEN_UNSET.toDouble(), cue.position.toDouble(), 0.0)
        assertEquals(Cue.DIMEN_UNSET.toDouble(), cue.size.toDouble(), 0.0)

        val italic = StyledCaptions.place(subtitle.getCues(8_000_000))[0]
        val italicText = italic.text as Spanned
        assertEquals(1, italicText.getSpans(0, italicText.length, StyleSpan::class.java).size)
    }

    @Test
    fun topCue_staysAtTheTop() {
        val cues = decode(TOP).getCues(6_000_000)
        assertTrue(StyledCaptions.containsStyled(cues))

        val placed = StyledCaptions.place(cues)

        assertEquals(1, placed.size)
        assertEquals("Hello Stonehenge!", placed[0].text.toString())
        assertEquals(0.14.toDouble(), placed[0].line.toDouble(), 0.0001)
        assertEquals(Cue.LINE_TYPE_FRACTION, placed[0].lineType)
        assertEquals(Cue.DIMEN_UNSET.toDouble(), placed[0].position.toDouble(), 0.0)
    }

    @Test
    fun cuesShownAtOnce_areDrawnTogether() {
        val cues = decode(TOP + "\n").getCues(6_000_000)
        val both = listOf(
            decode(STYLED).getCues(40_000_000)[0], // yellow, at the bottom
            decode(PLAIN).getCues(1_000_000)[0], // plain, at the bottom
            cues[0]
        ) // at the top

        val placed = StyledCaptions.place(both)

        assertEquals(2, placed.size)
        assertEquals("Hello Stonehenge!", placed[0].text.toString())
        // A cue without styles has its lines joined, as before (see WebvttCueParser)
        assertEquals("Yeah, and possibly earlier.\nI thought that carrying a giant was going to be difficult.", placed[1].text.toString())
        val bottom = placed[1].text as Spanned
        val colors = bottom.getSpans(0, bottom.length, ForegroundColorSpan::class.java)
        assertEquals(1, colors.size)
        assertEquals(0, bottom.getSpanStart(colors[0]))
        assertEquals("Yeah, and possibly earlier.".length, bottom.getSpanEnd(colors[0]))
    }

    @Test
    fun plainCues_aren_tStyled() {
        assertFalse(StyledCaptions.containsStyled(decode(PLAIN).getCues(1_000_000)))
        assertFalse(StyledCaptions.containsStyled(decode(AUTOMATIC).getCues(1_000_000)))
        assertFalse(StyledCaptions.containsStyled(decode(STYLED).getCues(4_500_000)))
    }

    @Test
    fun edgeEffectCopies_areDrawnOnce() {
        val cues = decode(KARAOKE_HEADER + KARAOKE_TOP + KARAOKE_TOP + KARAOKE_BOTTOM + KARAOKE_BOTTOM).getCues(1_500_000)

        val placed = StyledCaptions.place(cues)

        assertEquals(2, placed.size)
        assertEquals(1, countOf(placed[0].text, "Mou suteyou ka"))
        assertEquals(1, countOf(placed[1].text, "Should I throw it away"))

        // Without the styles too: put together, the copies are drawn once there as well
        val plain = StyledCaptions.together(StyledCaptions.withJoinedLines(cues))
        assertEquals(1, countOf(plain[0].text, "Should I throw it away"))
    }

    @Test
    fun topAndBottom_areApart_untilTheBottomOnesAreRaisedNearTheTopOne() {
        val karaoke = StyledCaptions.place(decode(KARAOKE_HEADER + KARAOKE_TOP + KARAOKE_BOTTOM).getCues(1_500_000))
        // Stonehenge's line at 14%
        val stonehenge = StyledCaptions.place(
            listOf(decode(PLAIN).getCues(1_000_000)[0], decode(TOP + "\n").getCues(6_000_000)[0])
        )

        assertEquals(2, karaoke.size)
        assertTrue(StyledCaptions.areApart(karaoke, 0.1f))
        assertTrue(StyledCaptions.areApart(karaoke, 0.45f))
        assertFalse(StyledCaptions.areApart(karaoke, 0.9f))
        assertEquals(2, stonehenge.size)
        assertTrue(StyledCaptions.areApart(stonehenge, 0.3f))
        assertFalse(StyledCaptions.areApart(stonehenge, 0.4f))
        // Only one
        assertTrue(StyledCaptions.areApart(karaoke.subList(1, 2), 0.9f))
    }

    @Test
    fun cuesInOnePlace_areTogether_oneUnderTheOther() {
        val cues = decode(KARAOKE_HEADER + KARAOKE_TOP + KARAOKE_BOTTOM).getCues(1_500_000)
        // As SubtitleManager#forceCenterAlignment leaves them: all in the middle at the bottom, one without text
        val centered = listOf(
            Cue.Builder().setText(cues[0].text!!).build(),
            Cue.Builder().setText("").build(),
            Cue.Builder().setText(cues[1].text!!).build()
        )

        val together = StyledCaptions.together(centered)

        assertEquals(1, together.size)
        val text = together[0].text as Spanned
        val string = text.toString()
        assertTrue(string.indexOf("Mou suteyou ka") < string.indexOf("Should I throw it away"))
        assertEquals(1, countOf(string, "\n"))
        // With their colors
        val colored = string.indexOf("suteyou ka")
        val colors = text.getSpans(colored, colored + 1, ForegroundColorSpan::class.java)
        assertEquals(1, colors.size)
        assertEquals(0xFF56AAEE.toInt(), colors[0].foregroundColor)
        // One alone is left as it is, and none has nothing to show
        assertSame(centered[0], StyledCaptions.together(centered.subList(0, 2))[0])
        assertTrue(StyledCaptions.together(Collections.singletonList(Cue.Builder().setText("").build())).isEmpty())
    }

    @Test
    fun decodedTrack_isToldAsStyled_untilTheNextTrack() {
        StyledCaptions.onTrackChanged()
        assertFalse(StyledCaptions.isTrackStyled())

        StyledCaptions.onFileDecoded(decode(STYLED))
        assertTrue(StyledCaptions.isTrackStyled())

        StyledCaptions.onTrackChanged()
        assertFalse(StyledCaptions.isTrackStyled())

        StyledCaptions.onFileDecoded(decode(PLAIN))
        assertFalse(StyledCaptions.isTrackStyled())
    }

    private fun countOf(text: CharSequence?, part: String): Int {
        val whole = text.toString()
        var count = 0

        var i = whole.indexOf(part)
        while (i >= 0) {
            count++
            i = whole.indexOf(part, i + part.length)
        }

        return count
    }

    /**
     * As the player's decoder hands it to SentenceSubtitles
     */
    private fun decode(webvtt: String): Subtitle {
        val format = Format.Builder().setId(null).setSampleMimeType(MimeTypes.TEXT_VTT).setSelectionFlags(0).setLanguage("en").build()
        val decoder = SubtitleDecoderFactory.DEFAULT.createDecoder(format)
        val decoded = arrayOfNulls<Subtitle>(1)

        try {
            val input: SubtitleInputBuffer = decoder.dequeueInputBuffer()!!
            val bytes = SecondSubtitles.normalizeWebVttStyleBlock(Util.getUtf8Bytes(webvtt))
            input.ensureSpaceForWrite(bytes.size)
            val data = input.data!!
            data.put(bytes)
            data.flip()
            input.timeUs = 0
            decoder.queueInputBuffer(input)

            var output: SubtitleOutputBuffer? = null

            var i = 0
            while (i < 200 && output == null) {
                output = decoder.dequeueOutputBuffer()

                if (output == null) {
                    Thread.sleep(5)
                }
                i++
            }

            // Media3's decoder has no transformer hook: the decoded subtitle is taken from its output buffer
            if (output != null) {
                decoded[0] = Helpers.getField(output, "subtitle") as Subtitle?
            }

            if (output == null || decoded[0] == null) {
                throw AssertionError("Not decoded")
            }

            return decoded[0]!!
        } finally {
            decoder.release()
        }
    }

    private companion object {
        // Styled captions (srv3) of Blue Box's "Farewell" opening (UyZ2OXwtpI0), as YouTube served them on 2026-12-08: every cue is
        // there twice, once per edge effect, in the same window (were in YouTubeWebvttStylesTest, for ExoPlayer 2's WebVTT parser)
        private const val KARAOKE_HEADER =
            "WEBVTT\nKind: captions\nLanguage: en\nStyle:\n" +
                "::cue(c.color56AAEE) { color: rgb(86,170,238);\n }\n" +
                "::cue(c.colorA0AAB4) { color: rgb(160,170,180);\n }\n" +
                "::cue(c.colorFEFEFE) { color: rgb(254,254,254);\n }\n" +
                "##\n\n"
        private const val KARAOKE_TOP =
            "00:00:01.018 --> 00:00:01.752 line:0%\n<c.colorA0AAB4>\u200B\u200B</c><c.colorFEFEFE>\u200B \u200BMou </c>" +
                "<c.color56AAEE>suteyou ka\u200B \u200B</c><c.colorA0AAB4>\u200B</c>\n\n"
        private const val KARAOKE_BOTTOM =
            "00:00:01.018 --> 00:00:04.188\n<c.colorA0AAB4>\u200B\u200B</c><c.colorFEFEFE>\u200B \u200BShould I throw it away" +
                "\u200B \u200B</c><c.colorA0AAB4>\u200B</c>\n\n"
        private const val STYLED =
            "WEBVTT\nKind: captions\nLanguage: en\nStyle:\n::cue(c.green) { color: green; }\n::cue(c.yellow) { color: yellow; }\n##\n\n" +
                "00:00:04.200 --> 00:00:05.000 line:85%\nAnd it was.\n\n" +
                "00:00:07.160 --> 00:00:11.760 position:56% line:91%\n<i>The county of Somerset is beautiful,\nall rolling hills and coastline.</i>\n\n" +
                "00:00:23.360 --> 00:00:24.680 size:44% position:22% line:91%\n-Hello, hello!\n<c.green> -Hello!</c>\n\n" +
                "00:00:39.680 --> 00:00:41.280 line:85%\n<c.yellow>Yeah, and possibly earlier.</c>\n\n"

        // Stonehenge's captions: a line at the top while something's shown at the bottom
        private const val TOP =
            "WEBVTT\nKind: captions\nLanguage: en\n\n" +
                "00:00:03.280 --> 00:00:05.680 position:63% line:85%\nand that’s actually part of the problem.\n\n" +
                "00:00:05.720 --> 00:00:08.280 line:14%\nHello Stonehenge!\n\n"

        // Without any: the subtitle position setting places them as before
        private const val PLAIN =
            "WEBVTT\nKind: captions\nLanguage: en\n\n" +
                "00:00:00.000 --> 00:00:03.720 line:91%\nI thought that carrying a giant\nwas going to be difficult.\n\n" +
                "00:00:04.200 --> 00:00:05.000 line:85%\nAnd it was.\n\n"

        // Automatic captions: the times of the words, and nothing else
        private const val AUTOMATIC =
            "WEBVTT\nKind: captions\nLanguage: en\n\n" +
                "00:00:00.160 --> 00:00:02.470 align:start position:0%\n \n" +
                "I<00:00:00.480><c> thought</c><00:00:00.640><c> that</c><00:00:00.960><c> carrying</c>\n\n" +
                "00:00:02.470 --> 00:00:02.480 align:start position:0%\nI thought that carrying a giant was\n \n\n"

        // A live stream's (see LiveCaptionChunkTest): low on the screen, as they're shown now
        private const val LIVE =
            "WEBVTT\nKind: captions\n\n" +
                "00:00:00.000 --> 00:00:02.000 align:start position:0% line:68%\nREPORTING FROM BANGOR\n\n"
    }
}
