package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.AdaptiveVideoFormat
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.formats.RegularVideoFormat
import java.lang.reflect.Field
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A live stream's answer the player can't play from (see VideoInfoService#firstPlayable): another client is tried for it
 */
class VideoInfoLiveTest {
    @Test
    fun aLiveStreamWithNothingToPlayHasNoLiveMedia() {
        assertTrue(liveInfo().hasNoLiveMedia())
    }

    @Test
    fun aManifestOrFormatsArePlayable() {
        val hls = liveInfo()
        set(hls, "mHlsManifestUrl", "https://manifest.googlevideo.com/api/manifest/hls_variant")
        assertFalse(hls.hasNoLiveMedia())

        val dash = liveInfo()
        set(dash, "mDashManifestUrl", "https://manifest.googlevideo.com/api/manifest/dash")
        assertFalse(dash.hasNoLiveMedia())

        val adaptive = liveInfo()
        set(adaptive, "mAdaptiveFormats", listOf(AdaptiveVideoFormat()))
        assertFalse(adaptive.hasNoLiveMedia())

        val regular = liveInfo()
        set(regular, "mRegularFormats", listOf(RegularVideoFormat()))
        assertFalse(regular.hasNoLiveMedia())
    }

    /**
     * Not live (e.g. a video, or a live stream that ended): played from its formats as any video
     */
    @Test
    fun notLiveIsntLiveMedia() {
        val info = liveInfo()
        set(info.getVideoDetails()!!, "mIsLive", false)

        assertFalse(info.hasNoLiveMedia())
    }

    private companion object {
        private fun liveInfo(): VideoInfo {
            val details = VideoDetails()
            set(details, "mIsLive", true)
            val info = VideoInfo()
            set(info, "mVideoDetails", details)

            return info
        }

        private fun set(target: Any, name: String, value: Any?) {
            val field: Field = target.javaClass.getDeclaredField(name)
            field.isAccessible = true
            field.set(target, value)
        }
    }
}
