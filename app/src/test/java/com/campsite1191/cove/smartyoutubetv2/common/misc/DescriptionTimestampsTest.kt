package com.campsite1191.cove.manager

import com.campsite1191.cove.manager.DescriptionTimestamps.Timestamp

import org.junit.Test

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue

class DescriptionTimestampsTest {
    @Test
    fun tracklist() {
        val timestamps = DescriptionTimestamps.parse(
            "Tracklist:\n0:00 Intro\n4:05 Second song\n1:02:03 Last song\n\nThanks for watching", 2 * HOUR_MS)

        assertEquals(3, timestamps.size)
        assertTimestamp(0, "0:00 Intro", timestamps[0])
        assertTimestamp(245_000, "4:05 Second song", timestamps[1])
        assertTimestamp(3_723_000, "1:02:03 Last song", timestamps[2])
    }

    @Test
    fun textIsTheLineAsWritten() {
        val timestamps = DescriptionTimestamps.parse("  00:00 - Intro\t\n[12:34] Ending \r\nOutro (59:59)", HOUR_MS)

        assertEquals("00:00 - Intro", timestamps[0].text)
        assertEquals("[12:34] Ending", timestamps[1].text)
        assertEquals("Outro (59:59)", timestamps[2].text)
        assertEquals(3_599_000L, timestamps[2].positionMs)
    }

    @Test
    fun firstTimeCodeOfTheLine() {
        val timestamps = DescriptionTimestamps.parse("0:30 - 1:30 The setup", HOUR_MS)

        assertEquals(1, timestamps.size)
        assertEquals(30_000L, timestamps[0].positionMs)
    }

    @Test
    fun notTimeCodes() {
        val description = "Shot in 16:9\nJohn 3.16:20\nLive at 12:30pm\nVersion 1:2:3:4\nScore 1:75\nNothing here"

        assertTrue(DescriptionTimestamps.parse(description, UNKNOWN_DURATION).isEmpty())
    }

    /**
     * The next one on the line is used when the first isn't a time (seconds past 59)
     */
    @Test
    fun invalidTimeSkipped() {
        val timestamps = DescriptionTimestamps.parse("1:75 then 2:15 Chorus\n1:60:00 Too many minutes", HOUR_MS)

        assertEquals(1, timestamps.size)
        assertEquals(135_000L, timestamps[0].positionMs)
    }

    @Test
    fun pastTheEndDropped() {
        val timestamps = DescriptionTimestamps.parse("0:00 Start\n10:00 End\n10:01 Too late\nRecorded 23:45", 600_000)

        assertEquals(2, timestamps.size)
        assertEquals(600_000L, timestamps[1].positionMs)
    }

    @Test
    fun unknownDurationKeepsAll() {
        assertEquals(2, DescriptionTimestamps.parse("0:00 Start\n9:59:59 Late", UNKNOWN_DURATION).size)
        assertEquals(2, DescriptionTimestamps.parse("0:00 Start\n9:59:59 Late", -1).size)
    }

    @Test
    fun noDescription() {
        assertTrue(DescriptionTimestamps.parse(null, HOUR_MS).isEmpty())
        assertTrue(DescriptionTimestamps.parse("", HOUR_MS).isEmpty())
    }

    @Test
    fun current_latestStartedOne() {
        val timestamps = DescriptionTimestamps.parse("1:00 A\n2:00 B\n3:00 C", HOUR_MS)

        assertNull(DescriptionTimestamps.current(timestamps, 59_999))
        assertSame(timestamps[0], DescriptionTimestamps.current(timestamps, 60_000))
        assertSame(timestamps[1], DescriptionTimestamps.current(timestamps, 179_999))
        assertSame(timestamps[2], DescriptionTimestamps.current(timestamps, HOUR_MS))
    }

    /**
     * Out of order (e.g. the same list twice, in two languages): the latest start, the first written of the same one
     */
    @Test
    fun current_outOfOrder() {
        val timestamps = DescriptionTimestamps.parse("2:00 B\n1:00 A\n2:00 B again", HOUR_MS)

        assertSame(timestamps[1], DescriptionTimestamps.current(timestamps, 90_000))
        assertSame(timestamps[0], DescriptionTimestamps.current(timestamps, 150_000))
        assertNull(DescriptionTimestamps.current(emptyList(), 150_000))
    }

    private fun assertTimestamp(positionMs: Long, text: String, timestamp: Timestamp) {
        assertEquals(positionMs, timestamp.positionMs)
        assertEquals(text, timestamp.text)
    }

    private companion object {
        const val HOUR_MS = 60 * 60 * 1_000L
        const val UNKNOWN_DURATION = 0L
    }
}
