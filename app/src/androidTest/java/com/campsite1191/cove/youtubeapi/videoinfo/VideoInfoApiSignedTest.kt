package com.campsite1191.cove.media.youtubeapi.videoinfo

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.innertube.initialresponse.InitialResponseService
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Test

/**
 * NOTE: testing with Duktape (native libs)!!!
 */
class VideoInfoApiSignedTest : BaseVideoInfoApiTest() {
    @Before
    fun setUp() {
        initBase()
        RetrofitOkHttpHelper.disableCompression = true
        RetrofitOkHttpHelper.authHeaders["Authorization"] = TestHelpers.authorizationValue
        RetrofitOkHttpHelper.authHeaders["X-Goog-Pageid"] = TestHelpers.pageIdTokenValue
    }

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

    @Ignore("Protected by CAPTCHA")
    @Test
    fun initialResponseTest() {
        testThatVideoInfoContainsRequiredFields(InitialResponseService.getVideoInfo(TestHelpers.VIDEO_ID_MUSIC_2, true)!!)
    }

    @Test
    fun testThatClientsHaveNonEmptyResponses() {
        val workingClients = ArrayList<String>()
        for (client in AppClient.entries) {
            // if (client.isPlaybackBroken()) {
            //    continue
            // }

            val result = getVideoInfo(client, TestHelpers.VIDEO_ID_CARTOON)
            // assertNotNull("Result not null for client " + client.name(), result);
            // assertFalse("Result is playable for client " + client.name(), result.isUnplayable());
            if (result != null && !result.isUnplayable()) {
                testThatVideoInfoContainsRequiredFields(result)
                workingClients.add(client.name)
            }
        }

        // workingClients = {java.util.ArrayList@28038}  size = 8
        // 0 = "TV"
        // 1 = "TV_LEGACY"
        // 2 = "TV_SIMPLY"
        // 3 = "TV_KIDS"
        // 4 = "TV_DOWNGRADED"
        // 5 = "ANDROID"
        // 6 = "ANDROID_SDK_LESS"
        // 7 = "ANDROID_REEL"
        assertTrue("Has at least 3 working clients", workingClients.size >= 3)
    }
}
