package com.campsite1191.cove.playback.exoplayer.other

import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Util
import androidx.media3.extractor.text.Subtitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/**
 * A translation put in step with the first subtitles. The translations are as YouTube pours them over the original's cues: its
 * times, its words moved (Rick Astley's French on 2026-12-14: "et ne te ferai jamais de mal ♪ ♪ Je ne").
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SubtitleAlignerTest {
    companion object {
        private const val SONG =
            "WEBVTT\n\n" +
                "00:00:01.000 --> 00:00:03.000\n♪ Never gonna give you up ♪\n\n" +
                "00:00:03.000 --> 00:00:05.000\n♪ Never gonna let you down ♪\n\n" +
                "00:00:05.000 --> 00:00:08.000\n♪ Never gonna run around\nand desert you ♪\n\n" +
                "00:00:08.000 --> 00:00:10.000\n♪ Never gonna make you cry ♪\n\n" +
                "00:00:10.000 --> 00:00:12.000\n♪ Never gonna say goodbye ♪\n\n"
        private const val SONG_FR =
            "WEBVTT\n\n" +
                "00:00:01.000 --> 00:00:03.000\n♪ Je ne t'abandonnerai jamais ♪ ♪ Je ne te\n\n" +
                "00:00:03.000 --> 00:00:05.000\nlaisserai jamais tomber ♪ ♪ Je ne te trahirai\n\n" +
                "00:00:05.000 --> 00:00:08.000\njamais ♪ ♪ Je ne te ferai jamais pleurer ♪ ♪ Je\n\n" +
                "00:00:08.000 --> 00:00:10.000\nne te dirai jamais adieu ♪\n\n" +
                "00:00:10.000 --> 00:00:12.000\n♪\n\n"
        private const val TALK =
            "WEBVTT\n\n" +
                "00:00:00.000 --> 00:00:02.000\nSo I want to talk\n\n" +
                "00:00:02.000 --> 00:00:04.000\nabout procrastination today.\n\n" +
                "00:00:04.000 --> 00:00:06.000\nIt is a big problem for many people\n\n" +
                "00:00:06.000 --> 00:00:09.000\naround the world, and honestly I am one of them, as you will see.\n\n" +
                "00:00:09.000 --> 00:00:11.000\nThank you.\n\n"
        private const val TALK_FR =
            "WEBVTT\n\n" +
                "00:00:00.000 --> 00:00:02.000\nJe veux donc parler de la\n\n" +
                "00:00:02.000 --> 00:00:04.000\nprocrastination aujourd'hui. C'est un gros\n\n" +
                "00:00:04.000 --> 00:00:06.000\nproblème pour beaucoup de gens dans le monde, et honnêtement j'en\n\n" +
                "00:00:06.000 --> 00:00:09.000\nfais partie, comme vous le verrez. Merci\n\n" +
                "00:00:09.000 --> 00:00:11.000\n.\n\n"

        // Automatic captions: no punctuation, lines rolling
        private const val AUTOMATIC =
            "WEBVTT\n\n" +
                "00:00:00.000 --> 00:00:02.000\nso I want to talk\n\n" +
                "00:00:02.000 --> 00:00:02.010\nso I want to talk\n\n" +
                "00:00:02.010 --> 00:00:04.000\nso I want to talk\nabout procrastination today it\n\n" +
                "00:00:04.000 --> 00:00:04.010\nabout procrastination today it\n\n" +
                "00:00:04.010 --> 00:00:06.000\nabout procrastination today it\nis a big problem for many people\n\n"
        private const val AUTOMATIC_FR =
            "WEBVTT\n\n" +
                "00:00:00.000 --> 00:00:02.000\ndonc je veux parler\n\n" +
                "00:00:02.010 --> 00:00:04.000\nde la procrastination aujourd'hui c'est\n\n" +
                "00:00:04.010 --> 00:00:06.000\nun gros problème pour beaucoup de gens\n\n"
    }

    @Test
    fun songLines_eachUnderItsOriginal() {
        val aligned = SubtitleAligner.align(decode(SONG), decode(SONG_FR), false)

        assertNotNull(aligned)
        val subtitle = aligned!!
        assertEquals("♪ Je ne t'abandonnerai jamais ♪", textAt(subtitle, 2_000_000))
        assertEquals("♪ Je ne te laisserai jamais tomber ♪", textAt(subtitle, 4_000_000))
        assertEquals("♪ Je ne te trahirai jamais ♪", textAt(subtitle, 6_500_000))
        assertEquals("♪ Je ne te ferai jamais pleurer ♪", textAt(subtitle, 9_000_000))
        assertEquals("♪ Je ne te dirai jamais adieu ♪", textAt(subtitle, 11_000_000))
    }

    @Test
    fun talkSentences_endWithTheOriginals() {
        val aligned = SubtitleAligner.align(decode(TALK), decode(TALK_FR), false)

        assertNotNull(aligned)
        val subtitle = aligned!!
        // The first sentence over both of its cues, whole: short enough
        assertEquals("Je veux donc parler de la procrastination aujourd'hui.", textAt(subtitle, 1_000_000))
        assertEquals("Je veux donc parler de la procrastination aujourd'hui.", textAt(subtitle, 3_900_000))
        assertEquals("Merci .", textAt(subtitle, 10_000_000))
    }

    /**
     * A long sentence over the original's cues, by their share of its text: its end with the original's
     */
    @Test
    fun longSentence_spreadOverTheOriginalsCues() {
        val aligned = SubtitleAligner.align(decode(TALK), decode(TALK_FR), false)

        assertNotNull(aligned)
        val subtitle = aligned!!
        val first = textAt(subtitle, 5_000_000)
        val second = textAt(subtitle, 8_000_000)
        assertTrue(first, first!!.startsWith("C'est un gros problème"))
        assertTrue(second, second!!.endsWith("comme vous le verrez."))
        assertEquals(
            "C'est un gros problème pour beaucoup de gens dans le monde, et honnêtement j'en fais partie, comme vous le verrez.",
            first + " " + second
        )
    }

    @Test
    fun unpunctuatedAutomaticCaptions_leftAsTheyCame() {
        assertNull(SubtitleAligner.align(decode(AUTOMATIC), decode(AUTOMATIC_FR), true))
    }

    @Test
    fun rollingLines_readOnce() {
        val segments = SubtitleAligner.segments(decode(AUTOMATIC), true)
        val texts = ArrayList<String>()

        for (segment in segments) {
            texts.add(segment.text)
        }

        assertEquals(listOf("so I want to talk", "about procrastination today it", "is a big problem for many people"), texts)
    }

    @Test
    fun sameLengths_pairedOneToOne() {
        val groups = SubtitleAligner.pair(intArrayOf(20, 30, 25, 40), intArrayOf(22, 33, 27, 44))

        assertNotNull(groups)
        val paired = groups!!
        assertEquals(4, paired.size)

        for (i in 0 until 4) {
            assertEquals(1, paired[i][0].size)
            assertEquals(i, paired[i][0][0])
            assertEquals(i, paired[i][1][0])
        }
    }

    /**
     * A sentence translated as two (or a note dropped): one original unit with two of the translation's, the others one to one
     */
    @Test
    fun oneSplitInTwo_pairedWithBoth() {
        val groups = SubtitleAligner.pair(intArrayOf(20, 60, 25), intArrayOf(21, 30, 32, 26))

        assertNotNull(groups)
        val paired = groups!!
        assertEquals(3, paired.size)
        assertEquals("[1]", paired[1][0].contentToString())
        assertEquals("[1, 2]", paired[1][1].contentToString())
    }

    /**
     * Thousands of sentences, not a square of costs: a 3 hour talk
     */
    @Test
    fun longTalk_pairedInTheBand() {
        val a = IntArray(6000)
        val b = IntArray(6100)
        a.fill(60)
        b.fill(59)

        assertNotNull(SubtitleAligner.pair(a, b))
    }

    /**
     * A TED talk's own translation that starts 8.5 s early: shown under its original, its cues as its translator made them
     */
    @Test
    fun ownCaptions_offByOneTime_shiftedIntoStep() {
        val shifted = SubtitleAligner.shift(decode(captions("Sentence", 10_000, 731)), decode(captions("Phrase", 1_500, 731)), false)

        assertNotNull(shifted)
        val subtitle = shifted!!
        assertEquals("Phrase 1", textAt(subtitle, 10_500_000))
        // The second cue of both: from 10 s + 1.5 s + 731 ms
        assertEquals("Phrase 2", textAt(subtitle, 12_500_000))
        assertNull(textAt(subtitle, 9_000_000))
    }

    @Test
    fun ownCaptions_inStep_leftAsTheyCame() {
        assertNull(SubtitleAligner.shift(decode(captions("Sentence", 10_000, 731)), decode(captions("Phrase", 10_000, 731)), false))
    }

    /**
     * Cut into cues otherwise by their translator (Kurzgesagt's): no one time puts them in step, they're left as they came
     */
    @Test
    fun ownCaptions_cutOtherwise_leftAsTheyCame() {
        assertNull(SubtitleAligner.shift(decode(captions("Sentence", 10_000, 731)), decode(captions("Phrase", 10_000, 997)), false))
    }

    @Test
    fun units_byNotes_andBySentences() {
        assertEquals(2, SubtitleAligner.units("♪ Je ne t'abandonnerai jamais ♪ ♪ Je ne te ♪", true).size)
        assertEquals(4, SubtitleAligner.units("Hallo. Wie geht's? Գիտեմ։ گفت؟", false).size)
        assertEquals(0, SubtitleAligner.units("♪ ♪ ♪", true).size)
    }

    /**
     * 30 cues of uneven lengths, as people's captions are ("Phrase 1", "Phrase 2"...): each 1.5 s and a part of 2.5 s the step
     * picks
     */
    private fun captions(word: String, startMs: Long, step: Int): String {
        val webvtt = StringBuilder("WEBVTT\n\n")
        var timeMs = startMs

        for (i in 1..30) {
            val endMs = timeMs + 1500 + i.toLong() * step % 2500
            webvtt.append(timestamp(timeMs)).append(" --> ").append(timestamp(endMs)).append('\n')
                .append(word).append(' ').append(i).append("\n\n")
            timeMs = endMs
        }

        return webvtt.toString()
    }

    private fun timestamp(ms: Long): String {
        return String.format(Locale.ROOT, "%02d:%02d:%02d.%03d", ms / 3_600_000, ms / 60_000 % 60, ms / 1000 % 60, ms % 1000)
    }

    private fun decode(webvtt: String): Subtitle {
        return SecondSubtitles.decode(Util.getUtf8Bytes(webvtt), MimeTypes.TEXT_VTT)
    }

    private fun textAt(subtitle: Subtitle, timeUs: Long): String? {
        val cues = subtitle.getCues(timeUs)

        return if (cues.isEmpty()) null else cues[0].text?.toString() ?: "null"
    }
}
