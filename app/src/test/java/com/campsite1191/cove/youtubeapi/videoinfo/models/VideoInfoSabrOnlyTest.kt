package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.AdaptiveVideoFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * An answer whose formats are only the SABR URL's (TV's for live and finished streams, 2026-11): played over SABR, but for a stream
 * that ended minutes ago and isn't processed yet
 */
class VideoInfoSabrOnlyTest {
    /**
     * Unplayable before 2026-11-15: the client was skipped for the next one's (VISIONOS 720p for a 4K stream)
     */
    @Test
    fun aLiveStreamsSabrFormatsArePlayable() {
        val videoInfo = info(true, true, sabrFormat(null))

        assertFalse(videoInfo.isUnplayable())
        assertTrue(videoInfo.containsAdaptiveVideoInfo())
    }

    @Test
    fun aFinishedStreamsSabrFormatsArePlayable() {
        val videoInfo = info(false, true, sabrFormat("221-7064"))

        assertFalse(videoInfo.isUnplayable())
        assertTrue(videoInfo.containsAdaptiveVideoInfo())
    }

    /**
     * Still the live stream's segments (no index range), and not live: untried over SABR, so another client's answer is taken
     */
    @Test
    fun aStreamThatJustEndedIsLeftToAnotherClient() {
        val videoInfo = info(false, true, sabrFormat(null))

        assertTrue(videoInfo.isUnplayable())
        assertFalse(videoInfo.containsAdaptiveVideoInfo())
    }

    /**
     * Its status is OK: the attempt says which check judged it unplayable (AWHPECZK read "unplayable OK")
     */
    @Test
    fun aStreamThatJustEndedSaysWhyItsUnplayable() {
        assertEquals(VideoInfo.UNPLAYABLE_POST_LIVE_SABR_ONLY, info(false, true, sabrFormat(null)).getUnplayableCause())
        assertNull(info(false, true, sabrFormat("221-7064")).getUnplayableCause())
        assertNull(info(true, true, sabrFormat(null)).getUnplayableCause())
    }

    /**
     * A video without an index range (e.g. an OTF upload) isn't a stream: as before
     */
    @Test
    fun aVideoWithoutIndexRangeIsntTakenForAStream() {
        assertFalse(info(false, false, sabrFormat(null)).isUnplayable())
    }

    @Test
    fun formatsWithUrlsArePlayable() {
        val format = sabrFormat(null)
        set(format, "url", "https://rr1---sn-test.googlevideo.com/videoplayback?itag=140&source=yt_live_broadcast")

        assertFalse(info(false, true, format).isUnplayable())
    }

    /**
     * YouTube refuses the client's live format URLs for some streams (403), while its SABR URL plays them: the URLs are cleared and the
     * answer is played from the SABR URL (see VideoInfoServiceBase#getDashInfoRefused)
     */
    @Test
    fun aRefusedFormatUrlLeavesTheSabrUrl() {
        val format = sabrFormat(null)
        set(format, "url", "https://rr1---sn-test.googlevideo.com/videoplayback?itag=140&source=yt_live_broadcast&live=1")
        val videoInfo = info(true, true, format)
        assertFalse(format.isBroken())

        format.clearUrl()

        assertTrue(format.isBroken())
        assertNull(format.getUrl())
        assertFalse(videoInfo.isUnplayable())
        assertTrue(videoInfo.containsAdaptiveVideoInfo())
    }

    /**
     * Formats without a URL of their own (nor a cipher to make one) are streamed by SABR, never as DASH: the iOS client's HLS manifest
     * for their high bitrate formats isn't asked for them (see VideoInfoService#applyFixesIfNeeded)
     */
    @Test
    fun formatsWithoutUrlsAreSabrFormats() {
        assertTrue(info(false, false, sabrFormat("221-7064")).isSabrFormats())
        assertTrue(info(true, true, sabrFormat(null)).isSabrFormats())
    }

    @Test
    fun formatsWithUrlsOrCiphersAreNotSabrFormats() {
        val withUrl = sabrFormat("221-7064")
        set(withUrl, "url", "https://rr1---sn-test.googlevideo.com/videoplayback?itag=248")
        val withCipher = sabrFormat("221-7064")
        set(withCipher, "signatureCipher", "s=abc&sp=sig&url=https%3A%2F%2Frr1---sn-test.googlevideo.com%2Fvideoplayback")

        assertFalse(info(false, false, withUrl).isSabrFormats())
        assertFalse(info(false, false, withCipher).isSabrFormats())
    }

    @Test
    fun noFormatsAreNotSabrFormats() {
        val none = VideoInfo()
        assertFalse(none.isSabrFormats())

        set(none, "adaptiveFormatsValue", emptyList<AdaptiveVideoFormat>())
        assertFalse(none.isSabrFormats())
    }

    companion object {
        private fun info(isLive: Boolean, isLiveContent: Boolean, format: AdaptiveVideoFormat): VideoInfo {
            val details = VideoDetails()
            set(details, "isLiveValue", isLive)
            set(details, "isLiveContentValue", isLiveContent)
            val info = VideoInfo()
            set(info, "videoDetailsValue", details)
            set(info, "adaptiveFormatsValue", listOf(format))

            return info
        }

        private fun sabrFormat(index: String?): AdaptiveVideoFormat {
            val format = AdaptiveVideoFormat()
            set(format, "mimeType", "video/webm; codecs=\"vp9\"")
            if (index != null) {
                set(format, "indexValue", index)
            }

            return format
        }

        private fun set(target: Any, name: String, value: Any?) {
            var type: Class<*>? = target.javaClass

            while (type != null) {
                val current = type
                try {
                    val field = current.getDeclaredField(name)
                    field.isAccessible = true
                    field.set(target, value)
                    return
                } catch (e: NoSuchFieldException) {
                    type = current.superclass
                }
            }

            throw NoSuchFieldException(name)
        }
    }
}
