package com.campsite1191.cove.media.youtubeapi.formatbuilders.mpdbuilder

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The manifest's length is the media's, to the ms: its whole seconds (lengthSeconds) are past the end (9lKpEOEbr0U: 1972 of
 * 1971.719 s), where a video stopped at its length never got ready over DASH and was reloaded from 0:00
 */
@RunWith(RobolectricTestRunner::class)
class YouTubeMPDBuilderDurationTest {
    @Test
    fun theLengthIsTheMediasToTheMs() {
        assertEquals("PT1971.792S", getDurationParam(1_971_792, "1972"))
        assertEquals("PT60.005S", getDurationParam(60_005, "60"))
    }

    @Test
    fun withoutTheMediasLengthItsWholeSeconds() {
        assertEquals("PT1972S", getDurationParam(-1, "1972"))
    }

    private fun getDurationParam(mediaDurationMs: Long, lengthSeconds: String): String {
        val info = Proxy.newProxyInstance(
            MediaItemFormatInfo::class.java.classLoader,
            arrayOf(MediaItemFormatInfo::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "getMediaDurationMs" -> mediaDurationMs
                "getLengthSeconds" -> lengthSeconds
                else -> if (method.returnType == java.lang.Boolean.TYPE) false else null
            }
        } as MediaItemFormatInfo

        val builder = YouTubeMPDBuilder.from(info)
        val method = YouTubeMPDBuilder::class.java.getDeclaredMethod("getDurationParamValue")
        method.isAccessible = true

        return method.invoke(builder) as String
    }
}
