package com.campsite1191.cove.playback.exoplayer.other

import com.campsite1191.cove.playback.exoplayer.other.CensoredWords.Range
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class CensoredWordsTest {
    // As the automatic captions write it: no-break spaces inside the brackets
    private val marker = "[ __ ]"

    /**
     * A line of rMyDvqnwIm4 ("you know, throwing [ __ ] up in the air."). The word is muted from a little before it starts
     * to a little after the next one starts.
     */
    @Test
    fun wordIsTimedOnItsOwn() {
        val json = captions(
            line(
                21039L,
                3201L,
                seg("you", 0L),
                seg(" know,", 80L),
                seg(" throwing", 240L),
                seg(" $marker", 481L),
                seg(" up", 721L),
                seg(" in", 881L)
            )
        )

        assertRanges(CensoredWords.findRanges(json), 21520L - CensoredWords.LEAD_MS, 21760L + CensoredWords.TRAIL_MS)
    }

    @Test
    fun markerWithPlainSpacesIsFound() {
        val json = captions(line(1000L, 3000L, seg("so", 0L), seg(" [ __ ]", 400L), seg(" it", 700L)))

        assertRanges(CensoredWords.findRanges(json), 1400L - CensoredWords.LEAD_MS, 1700L + CensoredWords.TRAIL_MS)
    }

    @Test
    fun otherBracketsAndUnderscoresAreNotCensoredWords() {
        val json = captions(line(1000L, 3000L, seg("[Music]", 0L), seg(" __init__", 400L), seg(" [_]", 700L), seg(" [ ___ ]", 900L)))

        assertTrue(CensoredWords.findRanges(json).isEmpty())
    }

    /**
     * The next word is on the next line, so the word ends with its line. Before a pause that's seconds later.
     */
    @Test
    fun lastWordOfALineLastsAtMostASecond() {
        val json = captions(line(1000L, 5000L, seg("what", 0L), seg(" $marker", 500L)))

        assertRanges(CensoredWords.findRanges(json), 1500L - CensoredWords.LEAD_MS, 1500L + CensoredWords.MAX_WORD_MS + CensoredWords.TRAIL_MS)
    }

    @Test
    fun shortLastWordEndsWithItsLine() {
        val json = captions(line(1000L, 700L, seg("what", 0L), seg(" $marker", 500L)))

        assertRanges(CensoredWords.findRanges(json), 1500L - CensoredWords.LEAD_MS, 1700L + CensoredWords.TRAIL_MS)
    }

    @Test
    fun wordAtTheStartOfTheVideoStartsAtZero() {
        val json = captions(line(50L, 2000L, seg(marker, 0L), seg(" off", 300L)))

        assertRanges(CensoredWords.findRanges(json), 0L, 350L + CensoredWords.TRAIL_MS)
    }

    /**
     * rMyDvqnwIm4 again: "[ __ ] The [ __ ] is in heat." The two ranges overlap, so they're one.
     */
    @Test
    fun closeWordsMergeIntoOneRange() {
        val json = captions(line(46719L, 3601L, seg(marker, 0L), seg(" The", 481L), seg(" $marker", 641L), seg(" is", 801L)))

        assertRanges(CensoredWords.findRanges(json), 46719L - CensoredWords.LEAD_MS, 47520L + CensoredWords.TRAIL_MS)
    }

    @Test
    fun rangesAreSortedWhateverTheOrderOfTheLines() {
        val json = captions(line(9000L, 2000L, seg(marker, 0L), seg(" b", 300L)), line(2000L, 2000L, seg(marker, 0L), seg(" a", 300L)))

        assertRanges(
            CensoredWords.findRanges(json),
            2000L - CensoredWords.LEAD_MS,
            2300L + CensoredWords.TRAIL_MS,
            9000L - CensoredWords.LEAD_MS,
            9300L + CensoredWords.TRAIL_MS
        )
    }

    /**
     * The automatic captions have events with no words (new lines) and events with no segments (the window)
     */
    @Test
    fun eventsWithoutWordsAreSkipped() {
        val window = JSONObject().put("tStartMs", 0).put("dDurationMs", 99000).put("id", 1)
        val json = captions(window, line(2950L, 2570L, seg("\n", 0L)), line(5000L, 2000L, seg(marker, 0L), seg(" x", 200L)))

        assertRanges(CensoredWords.findRanges(json), 5000L - CensoredWords.LEAD_MS, 5200L + CensoredWords.TRAIL_MS)
    }

    @Test
    fun nothingCensoredIsNoRanges() {
        assertTrue(CensoredWords.findRanges(captions(line(0L, 1000L, seg("hello", 0L)))).isEmpty())
        assertTrue(CensoredWords.findRanges("{}").isEmpty())
    }

    /**
     * A refused request may still answer 200 with an empty body
     */
    @Test(expected = JSONException::class)
    fun emptyBodyIsAnError() {
        CensoredWords.findRanges("")
    }

    @Test
    fun rangeHoldsItsStartButNotItsEnd() {
        val range = Range(1000L, 2000L)

        assertFalse(range.contains(999L))
        assertTrue(range.contains(1000L))
        assertTrue(range.contains(1999L))
        assertFalse(range.contains(2000L))
    }

    @Test
    fun missingLineDurationLastsTheLongestWord() {
        val event = JSONObject().put("tStartMs", 1000L).put("segs", JSONArray().put(seg(marker, 500L)))

        assertRanges(
            CensoredWords.findRanges(captions(event)),
            1500L - CensoredWords.LEAD_MS,
            1500L + CensoredWords.MAX_WORD_MS + CensoredWords.TRAIL_MS
        )
    }

    @Test
    fun nextSegmentWithoutOffsetFallsBackToLineEnd() {
        val json = captions(line(1000L, 700L, seg(marker, 500L), seg(" next", 0L)))

        assertRanges(CensoredWords.findRanges(json), 1500L - CensoredWords.LEAD_MS, 1700L + CensoredWords.TRAIL_MS)
    }

    @Test
    fun timingBeforeStartOfVideoIsIgnored() {
        val seg = JSONObject().put("utf8", marker).put("tOffsetMs", -5000L)
        val json = captions(line(0L, 1000L, seg))

        assertTrue(CensoredWords.findRanges(json).isEmpty())
    }

    private fun assertRanges(ranges: List<Range>, vararg bounds: Long) {
        assertEquals(ranges.toString(), (bounds.size / 2).toLong(), ranges.size.toLong())

        for (i in ranges.indices) {
            assertEquals("start of $i", bounds[i * 2], ranges[i].startMs)
            assertEquals("end of $i", bounds[i * 2 + 1], ranges[i].endMs)
        }
    }

    private fun captions(vararg events: JSONObject): String {
        val array = JSONArray()

        for (event in events) {
            array.put(event)
        }

        return JSONObject().put("wireMagic", "pb3").put("events", array).toString()
    }

    private fun line(startMs: Long, durationMs: Long, vararg segs: JSONObject): JSONObject {
        val array = JSONArray()

        for (seg in segs) {
            array.put(seg)
        }

        return JSONObject().put("tStartMs", startMs).put("dDurationMs", durationMs).put("wWinId", 1).put("segs", array)
    }

    /**
     * The first word of a line has no offset
     */
    private fun seg(text: String, offsetMs: Long): JSONObject {
        val seg = JSONObject().put("utf8", text)

        return if (offsetMs > 0) seg.put("tOffsetMs", offsetMs) else seg
    }
}
