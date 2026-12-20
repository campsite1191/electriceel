package com.campsite1191.cove.sharedutils.helpers

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Digits alone may still be out of a long's range (20 or more): the default, as parseInt gives, not a NumberFormatException. A live
 * segment's header parsed with it failed the fetch so (see MediaServiceCore's DashInfoContent, RFH1606Q #28).
 */
@RunWith(RobolectricTestRunner::class)
class HelpersParseLongTest {
    @Test
    fun digitsOutOfRangeAreTheDefault() {
        assertEquals(-1L, Helpers.parseLong("99999999999999999999"))
        assertEquals(7L, Helpers.parseLong("99999999999999999999", 7L))
        assertEquals(7L, Helpers.parseLong("9223372036854775808", 7L)) // Long.MAX_VALUE + 1
        assertEquals(7L, Helpers.parseLong("-<REDACTED:pii>", 7L)) // Long.MIN_VALUE - 1
        assertEquals(7L, Helpers.parseLong(arrayOf("1", "99999999999999999999"), 1, 7L))

        // The bounds themselves still parse
        assertEquals(Long.MAX_VALUE, Helpers.parseLong("9223372036854775807", 7L))
        assertEquals(Long.MIN_VALUE, Helpers.parseLong("-9223372036854775808", 7L))
    }
}
