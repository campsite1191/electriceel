package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A live segment's headers, as their patterns matched them (see VideoInfoServiceBase#getCumulativeDashInfo): a field a segment doesn't
 * have, or an empty number, is -1, not a NumberFormatException that fails the fetch (RFH1606Q #28). Its durations are then 0 or less, and
 * the dash info is asked again (see DashInfoBase#getStartSegmentNum, VideoInfo#sync).
 */
class DashInfoContentTest {
    /**
     * None of the patterns matched (another segment's headers)
     */
    @Test
    fun aSegmentWithoutItsFieldsFailsNothing() {
        val info = content(null, null, null)

        assertTrue(info.getSegmentDurationUs() <= 0)
        assertEquals(-1, info.getStartSegmentNum())
        info.getStartSegmentTimeUs() // doesn't throw
    }

    /**
     * Each pattern takes "(\d*)": a header of no digits matches as ""
     */
    @Test
    fun emptyNumbersFailNothing() {
        val info = content("", "", "")

        assertTrue(info.getSegmentDurationUs() <= 0)
        assertEquals(-1, info.getStartSegmentNum())
    }

    /**
     * The head's number given, its time not: no duration
     */
    @Test
    fun aSegmentWithoutItsStreamDurationHasNone() {
        val info = content("309188", "1664281048614296", "")

        assertTrue(info.getSegmentDurationUs() <= 0)
        assertEquals(-1, info.getStartSegmentNum())
    }

    /**
     * Digits alone, too many for a long
     */
    @Test
    fun aNumberOutOfRangeFailsNothing() {
        val info = content("309188", "99999999999999999999", "99999999999999999999")

        assertTrue(info.getSegmentDurationUs() <= 0)
        assertEquals(-1, info.getStartSegmentNum())
    }

    /**
     * As the converter sets them (see RegExp)
     */
    private fun content(lastSegmentNum: String?, lastSegmentTimeUs: String?, streamDurationUs: String?): DashInfoContent {
        val info = DashInfoContent()
        set(info, "mLastSegmentNumStr", lastSegmentNum)
        set(info, "mLastSegmentTimeUs", lastSegmentTimeUs)
        set(info, "mStreamDurationUs", streamDurationUs)

        return info
    }

    private fun set(target: Any, name: String, value: Any?) {
        val field = target.javaClass.getDeclaredField(name)
        field.isAccessible = true
        field.set(target, value)
    }
}
