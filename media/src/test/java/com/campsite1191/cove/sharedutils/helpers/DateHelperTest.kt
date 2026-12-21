package com.campsite1191.cove.sharedutils.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
class DateHelperTest {
    @Test
    fun testToUnixTimeMs() {
        val timeMs = DateHelper.toUnixTimeMs("2022-09-11T23:39:38+00:00")
        assertEquals("time equals", 1662939578000L, timeMs)

        val timeMs2 = DateHelper.toUnixTimeMs("2022-09-16T04:39:06")
        assertTrue("time not null", timeMs2 > 0)
    }

    /**
     * One format for every locale: 24-hour, no AM/PM
     */
    @Test
    fun testToShortTimeIs24Hour() {
        val calendar = Calendar.getInstance()
        calendar.set(2022, Calendar.SEPTEMBER, 11, 23, 39, 0)
        calendar.set(Calendar.MILLISECOND, 0)

        assertEquals("23:39", DateHelper.toShortTime(calendar.timeInMillis))
    }
}
