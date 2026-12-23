package com.campsite1191.cove.media.youtubeapi.videoinfo.V2

import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.media.youtubeapi.videoinfo.V2.FetchStages.Stage
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoDetails
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfo
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.AdaptiveVideoFormat

import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Collections

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

/**
 * The high bitrate formats come in the iOS client's HLS manifest, which the player plays only merged with DASH formats: with SABR
 * formats, its request was waited for and unused, 83-606 ms on many starts and 12.2 s once (RFH1606Q jZ5fuS2R0eE, 4A6ZHHRE, AX3FKJJ1,
 * X1VT1GQG). See VideoInfoService#applyFixesIfNeeded.
 */
@RunWith(RobolectricTestRunner::class)
class SabrHlsFixTest {
    @After
    fun tearDown() {
        FetchStages.close()
        FetchStages.take(VIDEO_ID)
    }

    /**
     * A 1080p answer with no HLS manifest, the extended HLS formats on: only its formats being SABR's keeps the request from being made
     */
    @Test
    fun sabrFormatsAskForNoHlsFix() {
        val info = fullHdInfo()
        assertTrue(info.isSabrFormats())
        assertTrue(info.isExtendedHlsFormatsBroken())
        assertTrue(MediaServiceData.instance().isFormatEnabled(MediaServiceData.FORMATS_EXTENDED_HLS))

        FetchStages.open(VIDEO_ID)

        try {
            applyFixesIfNeeded(info)
        } finally {
            FetchStages.close()
        }

        assertNull(info.getHlsManifestUrl())

        for (stage: Stage in FetchStages.take(VIDEO_ID)) {
            assertNotEquals("HLS fix", stage.name)
        }
    }

    private fun applyFixesIfNeeded(info: VideoInfo) {
        val method = VideoInfoService::class.java.getDeclaredMethod(
            "applyFixesIfNeeded", VideoInfo::class.java, String::class.java, String::class.java)
        method.isAccessible = true
        method.invoke(VideoInfoService.instance(), info, VIDEO_ID, null)
    }

    /**
     * A video's (not a stream's) answer of SABR formats only, 1080p first, with its seek previews and without subtitles: nothing else
     * for the fixes to get
     */
    private fun fullHdInfo(): VideoInfo {
        val format = AdaptiveVideoFormat()
        set(format, "mMimeType", "video/webm; codecs=\"vp9\"")
        set(format, "mQualityLabel", "1080p")
        set(format, "mIndex", "221-7064")
        val info = VideoInfo()
        set(info, "mVideoDetails", VideoDetails())
        set(info, "mAdaptiveFormats", Collections.singletonList(format))
        set(info, "mStoryboardSpec",
            "https://i.ytimg.com/sb/$VIDEO_ID/storyboard3_L\$L/\$N.jpg|48#27#100#10#10#0#default#rs\$test")

        return info
    }

    private fun set(target: Any, name: String, value: Any?) {
        var type: Class<*>? = target.javaClass

        while (true) {
            try {
                val field = type!!.getDeclaredField(name)
                field.isAccessible = true
                field.set(target, value)
                return
            } catch (e: NoSuchFieldException) {
                type = type!!.superclass

                if (type == null) {
                    throw e
                }
            }
        }
    }

    private companion object {
        const val VIDEO_ID = "sabrHlsFix1"
    }
}
