package com.campsite1191.cove.media.mediaserviceinterfaces.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Proxy

/**
 * A video's length to the ms. Its whole seconds (lengthSeconds) are rounded, past the media's end (9lKpEOEbr0U: 1972 of
 * 1971.719 s), where a stopped video's player didn't get ready
 */
class MediaItemFormatInfoTest {
    @Test
    fun theLongestFormatIsTheLength() {
        assertEquals(1_971_792L, MediaItemFormatInfo.getMediaDurationMs(
                listOf(format(1_971_719), format(1_971_792), format(1_971_741)), "1972"))
    }

    /**
     * Rounded down, the whole seconds cut the end off (#43): the formats' length is longer
     */
    @Test
    fun aMediaLongerThanItsWholeSecondsIsntCutShort() {
        assertEquals(1_971_400L, MediaItemFormatInfo.getMediaDurationMs(listOf(format(1_971_400)), "1971"))
    }

    /**
     * More than a second off the whole seconds, a format's length is bogus
     */
    @Test
    fun aBogusFormatLengthIsLeftOut() {
        assertEquals(1_971_792L, MediaItemFormatInfo.getMediaDurationMs(listOf(format(5_000_000), format(1_971_792)), "1972"))
        assertEquals(1_972_000L, MediaItemFormatInfo.getMediaDurationMs(listOf(format(60_000)), "1972"))
    }

    @Test
    fun withoutFormatLengthsItsWholeSeconds() {
        assertEquals(1_972_000L, MediaItemFormatInfo.getMediaDurationMs(listOf(format(0), format(-1)), "1972"))
        assertEquals(1_972_000L, MediaItemFormatInfo.getMediaDurationMs(null, "1972"))
    }

    @Test
    fun neitherKnownIsUnknown() {
        assertEquals(-1L, MediaItemFormatInfo.getMediaDurationMs(emptyList(), null))
        assertEquals(-1L, MediaItemFormatInfo.getMediaDurationMs(emptyList(), "0"))
        assertEquals(-1L, MediaItemFormatInfo.getMediaDurationMs(listOf<MediaFormat?>(null), "abc"))
    }

    /**
     * Its approxDurationMs only
     */
    private fun format(approxDurationMs: Int): MediaFormat {
        return Proxy.newProxyInstance(MediaFormat::class.java.classLoader, arrayOf(MediaFormat::class.java)) { _, method, _ ->
            if (method.name == "getApproxDurationMs") approxDurationMs else null
        } as MediaFormat
    }
}
