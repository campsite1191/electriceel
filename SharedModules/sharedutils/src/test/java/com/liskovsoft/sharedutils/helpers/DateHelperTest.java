package com.liskovsoft.sharedutils.helpers;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.Calendar;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
public class DateHelperTest {
    @Test
    public void testToUnixTimeMs() {
        long timeMs = DateHelper.toUnixTimeMs("2022-09-11T23:39:38+00:00");
        assertEquals("time equals", 1662939578000L, timeMs);

        long timeMs2 = DateHelper.toUnixTimeMs("2022-09-16T04:39:06");
        assertTrue("time not null", timeMs2 > 0);
    }

    /**
     * One format for every locale: 24-hour, no AM/PM
     */
    @Test
    public void testToShortTimeIs24Hour() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(2022, Calendar.SEPTEMBER, 11, 23, 39, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        assertEquals("23:39", DateHelper.toShortTime(calendar.getTimeInMillis()));
    }
}