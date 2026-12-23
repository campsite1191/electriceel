package com.campsite1191.cove.media.youtubeapi.videoinfo

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Test

/**
 * NOTE: testing with Duktape (native libs)!!!
 */
class VideoInfoApiUnsignedTest : BaseVideoInfoApiTest() {
    @Before
    fun setUp() {
        initBase()
        RetrofitOkHttpHelper.disableCompression = true
        RetrofitOkHttpHelper.authHeaders.clear()
    }

    @Ignore("Require sign-in")
    @Test
    fun testThatAgeRestrictedVideoContainsRequiredFields() {
        testThatNonLiveVideoInfoContainsRequiredFields(getVideoInfo(TestHelpers.VIDEO_ID_AGE_RESTRICTED)!!)
    }

    @Test
    fun testThatUnavailableVideoContainsRequiredFields() {
        testThatNonLiveVideoInfoContainsRequiredFields(getVideoInfo(TestHelpers.VIDEO_ID_UNAVAILABLE)!!)
    }

    @Test
    fun testThatLiveVideoContainsSpecificFields() {
        testThatLiveVideoContainsSpecificFields(getVideoInfo(TestHelpers.VIDEO_ID_LIVE)!!)
    }

    @Test
    fun testThatVideoWithCaptionsContainsRequiredFields() {
        testThatVideoWithCaptionsContainsRequiredFields(getVideoInfo(TestHelpers.VIDEO_ID_CAPTIONS)!!)
    }

    @Test
    fun testSabrFormats() {
        val videoInfo = getVideoInfo(AppClient.WEB, TestHelpers.VIDEO_ID_MUSIC_2)
        decipherFormats(videoInfo)
        assertTrue("Sabr format exists", TestHelpers.urlExists(videoInfo.getServerAbrStreamingUrl()))
    }
}
