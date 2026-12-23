package com.campsite1191.cove.util

import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class CompactInfoTest {
    /**
     * The player's line: the date alone, the event words kept
     */
    @Test
    fun withoutDatePrefix() {
        assertEquals("Nov 10, 2014", CompactInfo.withoutDatePrefix("Published on Nov 10, 2014"))
        assertEquals("Nov 10, 2014", CompactInfo.withoutDatePrefix("Uploaded on Nov 10, 2014"))
        assertEquals("Oct 7, 2026", CompactInfo.withoutDatePrefix("published on Oct 7, 2026"))
        assertEquals("Streamed live on Oct 6, 2026", CompactInfo.withoutDatePrefix("Streamed live on Oct 6, 2026"))
        assertEquals("23M views", CompactInfo.withoutDatePrefix("23M views"))
    }

    @Test
    fun shortViewsKeepTheirDigits() {
        assertEquals("1.2M", compact("1.2M views"))
        assertEquals("231K", compact("231K views"))
        assertEquals("3B", compact("3B views"))
        assertEquals("1.2K", compact("1.2K views"))
    }

    /**
     * Cut like YouTube's: one decimal below ten, never rounded up
     */
    @Test
    fun fullViewsAreCut() {
        assertEquals("231K", compact("231,491 views"))
        assertEquals("2.7K", compact("2,767 views"))
        assertEquals("1.2M", compact("1,299,999 views"))
        assertEquals("1K", compact("1,000 views"))
        assertEquals("3B", compact("3,068,080,060 views"))
        assertEquals("446", compact("446 views"))
        assertEquals("1", compact("1 view"))
        assertEquals("0", compact("No views"))
    }

    @Test
    fun agesAreShortened() {
        assertEquals("30s", compact("30 seconds ago"))
        assertEquals("5min", compact("5 minutes ago"))
        assertEquals("9h", compact("9 hours ago"))
        assertEquals("2d", compact("2 days ago"))
        assertEquals("1w", compact("1 week ago"))
        assertEquals("11m", compact("11 months ago"))
        assertEquals("3y", compact("3 years ago"))
    }

    /**
     * The word that tells it was live or a premiere stays
     */
    @Test
    fun agesKeepWhatHappened() {
        assertEquals("Streamed 2d", compact("Streamed 2 days ago"))
        assertEquals("Streamed 15h", compact("Streamed live 15 hours ago"))
        assertEquals("Premiered 3w", compact("Premiered 3 weeks ago"))
    }

    @Test
    fun wholeLineIsShortened() {
        assertEquals("PBS • 205K • 7d", compact("PBS • 205K views • 7 days ago"))
        assertEquals("Nathan Grennan • 1m", compact("Nathan Grennan • 1 month ago • @nathangrennan4804"))
    }

    @Test
    fun handleIsDropped() {
        assertEquals("Some Channel", compact("Some Channel • @somechannel"))
        assertEquals("Some Channel • 3d", compact("Some Channel • 3 days ago • @somechannel"))
        assertEquals("2d", compact("@somechannel • 2 days ago"))
        assertEquals("", compact("@somechannel"))
        assertEquals("", compact("@one • @two"))
        // Not a handle alone
        assertEquals("Ask @someone • 2d", compact("Ask @someone • 2 days ago"))
    }

    @Test
    fun youTubeDatesBecomeAges() {
        assertEquals("2w", compact("Published on Sep 23, 2026"))
        assertEquals("12h", compact("Oct 7, 2026"))
        assertEquals("1y", compact("Uploaded on Oct 6, 2025"))
        assertEquals("Streamed 1d", compact("Streamed live on Oct 6, 2026"))
        assertEquals("Premiered 9m", compact("Premiered Dec 31, 2025"))
    }

    /**
     * The app's own dates (see DateHelper.toShortDate), e.g. of RSS feeds and of upcoming videos
     */
    @Test
    fun appDatesBecomeAges() {
        assertEquals("Some Channel • 1.2K • 2d", compact("Some Channel • 1.2K views • Mon Oct 5 2026"))
        assertEquals("Premieres in 3d", compact("Premieres Sat Oct 10 2026 9:00 PM"))
        assertEquals("Premieres in 9h", compact("Premieres Wed Oct 7 2026 9:00 PM"))
    }

    /**
     * A day alone doesn't tell the hour: today counts from midnight, never "0d" (it's noon)
     */
    @Test
    fun dayOfTodayCountsFromMidnight() {
        assertEquals("Some Channel • 581K • 12h", compact("Some Channel • 581K views • Oct 7, 2026"))
        assertEquals("12h", compact("Wed Oct 7 2026"))
        assertEquals("30min", CompactInfo.getAge(NOW_MS - 12 * 60 * 60 * 1_000, NOW_MS - 11 * 60 * 60 * 1_000 - 30 * 60 * 1_000, false))
    }

    @Test
    fun ageIsFoundInTheLine() {
        assertTrue(CompactInfo.hasAge("Some Channel • 581K views • 6 hours ago"))
        assertTrue(CompactInfo.hasAge("Some Channel • Published on Sep 23, 2026"))
        assertFalse(CompactInfo.hasAge("Some Channel • @somechannel"))
        assertFalse(CompactInfo.hasAge(null))
    }

    @Test
    fun streamedIsFoundInTheLine() {
        assertTrue(CompactInfo.isStreamed("Craft Computing • 3.8K views • Streamed 5 hours ago"))
        assertTrue(CompactInfo.isStreamed("Some Channel • Streamed live 15 hours ago"))
        assertTrue(CompactInfo.isStreamed("Some Channel • Streamed live on Oct 6, 2026"))
        assertTrue(CompactInfo.isStreamed("Streamed 2 days ago"))
        assertTrue(CompactInfo.isStreamed("⁨Some Channel⁩ • ⁨Streamed 2 days ago⁩"))
    }

    /**
     * A name that starts with the word, the other dates, a live stream and another language aren't one
     */
    @Test
    fun streamedNeedsItsDate() {
        assertFalse(CompactInfo.isStreamed("Streamed Gaming • 1.2K views • 3 days ago"))
        assertFalse(CompactInfo.isStreamed("Some Channel • Premiered 3 days ago"))
        assertFalse(CompactInfo.isStreamed("Some Channel • Started streaming 2 hours ago"))
        assertFalse(CompactInfo.isStreamed("Some Channel • 1.2K watching"))
        assertFalse(CompactInfo.isStreamed("Some Channel • Streamed"))
        assertFalse(CompactInfo.isStreamed("Канал • Трансляция закончилась 3 дня назад"))
        assertFalse(CompactInfo.isStreamed(null))
    }

    @Test
    fun streamedComesOffTheDate() {
        assertEquals(
            "Craft Computing • 3.8K views • 5 hours ago",
            CompactInfo.removeStreamed("Craft Computing • 3.8K views • Streamed 5 hours ago").toString()
        )
        assertEquals("Some Channel • 15 hours ago", CompactInfo.removeStreamed("Some Channel • Streamed live 15 hours ago").toString())
        assertEquals("Some Channel • Oct 6, 2026", CompactInfo.removeStreamed("Some Channel • Streamed live on Oct 6, 2026").toString())
        assertEquals("2 days ago", CompactInfo.removeStreamed("Streamed 2 days ago").toString())
        // The marks around the part stay
        assertEquals(
            "⁨Some Channel⁩ • ⁨2 days ago⁩",
            CompactInfo.removeStreamed("⁨Some Channel⁩ • ⁨Streamed 2 days ago⁩").toString()
        )
        // The date without the word still compacts for a short
        assertEquals("Some Channel • 1d", compact(CompactInfo.removeStreamed("Some Channel • Streamed live on Oct 6, 2026").toString()))
    }

    @Test
    fun lineWithoutStreamedIsLeftAsItIs() {
        val name = "Streamed Gaming • 1.2K views • 3 days ago"

        assertSame(name, CompactInfo.removeStreamed(name))
        assertNull(CompactInfo.removeStreamed(null))
    }

    @Test
    fun streamedComesOffWithTheOtherPartsStyled() {
        val info = SpannableString("LIVE • Streamed 2 days ago")
        val red = ForegroundColorSpan(0xFFFF0000.toInt())
        info.setSpan(red, 0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

        val result = CompactInfo.removeStreamed(info)
        val spanned = result as Spanned

        assertEquals("LIVE • 2 days ago", result.toString())
        assertEquals(0, spanned.getSpanStart(red))
        assertEquals(4, spanned.getSpanEnd(red))
    }

    @Test
    fun datesToComeTellTheTimeLeft() {
        assertEquals("Scheduled in 11m", compact("Scheduled for Sep 24, 2027"))
        assertEquals("Premieres in 2w", compact("Premieres Oct 21, 2026"))
    }

    /**
     * A channel or a title isn't a count or a date, nor is anything in another language
     */
    @Test
    fun otherTextIsLeftAsItIs() {
        val live = "Some Channel • 1.2K watching"
        val other = "Канал • 1,2 млн просмотров • 3 дня назад"

        assertSame(live, CompactInfo.compact(live, NOW_MS))
        assertSame(other, CompactInfo.compact(other, NOW_MS))
        assertEquals("Top 10 of 2 years", compact("Top 10 of 2 years"))
        assertEquals("Daily News Oct 7, 2026 • 2d", compact("Daily News Oct 7, 2026 • 2 days ago"))
        assertNull(CompactInfo.compact(null, NOW_MS))
    }

    @Test
    fun otherPartsKeepTheirStyle() {
        val info = SpannableString("Some Channel • 1.2M views • LIVE")
        val red = ForegroundColorSpan(0xFFFF0000.toInt())
        info.setSpan(red, info.length - 4, info.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

        val result = CompactInfo.compact(info, NOW_MS)
        val spanned = result as Spanned

        assertEquals("Some Channel • 1.2M • LIVE", result.toString())
        assertEquals(result.length - 4, spanned.getSpanStart(red))
        assertEquals(result.length, spanned.getSpanEnd(red))
    }

    /**
     * The player's line shows the whole age, not the short one: "12 years ago", "in 3 days" for a date to come
     */
    @Test
    fun datesAreFullAges() {
        assertEquals("11y", compact("Nov 10, 2014"))
        assertTrue(CompactInfo.hasAge("Nov 10, 2014"))
        assertEquals("11 years ago", fullAge("Nov 10, 2014"))
        assertEquals("3 days ago", fullAge("Oct 4, 2026"))
        assertEquals("in 3 days", fullAge("Oct 10, 2026"))
        assertEquals("Premieres in 5 days", fullAge("Premieres Oct 12, 2026"))
        // Already an age: left as it is
        assertEquals("9 hours ago", fullAge("9 hours ago"))
        // Not a date
        assertEquals("Blender", fullAge("Blender"))
    }

    private companion object {
        private val NOW_MS = getTimeMs(2026, Calendar.OCTOBER, 7, 12, 0) // Wed Oct 7 2026, noon

        private fun fullAge(info: String): String? = CompactInfo.fullAge(info, NOW_MS)?.toString()

        private fun compact(info: String): String? = CompactInfo.compact(info, NOW_MS)?.toString()

        private fun getTimeMs(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
            val calendar = Calendar.getInstance()
            calendar.clear()
            calendar.set(year, month, day, hour, minute)
            return calendar.timeInMillis
        }
    }
}
