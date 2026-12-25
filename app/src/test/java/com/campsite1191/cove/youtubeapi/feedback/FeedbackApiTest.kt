package com.campsite1191.cove.media.youtubeapi.feedback

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.youtubeapi.feedback.models.FeedbackResponse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import retrofit2.Call

@org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
@RunWith(RobolectricTestRunner::class)
class FeedbackApiTest {
    private lateinit var mService: FeedbackApi

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        ShadowLog.stream = System.out // catch Log class output

        mService = RetrofitHelper.create(FeedbackApi::class.java)

        RetrofitOkHttpHelper.authHeaders["Authorization"] = TestHelpers.authorizationValue
    }

    @Test
    fun testThatFeedbackIsSuccessful() {
        val wrapper: Call<FeedbackResponse> = mService.setNotInterested(FeedbackApiHelper.getNotInterestedQuery(SAMPLE_TOKEN))

        val feedbackResponse = RetrofitHelper.get(wrapper)!!

        assertTrue("Feedback successful", feedbackResponse.isProcessed())
    }

    @Test
    fun testThatReasonsNotEmpty() {
        val wrapper: Call<FeedbackResponse> = mService.setNotInterested(FeedbackApiHelper.getNotInterestedQuery(SAMPLE_TOKEN))

        val feedbackResponse = RetrofitHelper.get(wrapper)!!

        assertNotNull("Has dialog title", feedbackResponse.titleProp)
        assertNotNull("Has reasons", feedbackResponse.reasonsProp)
    }

    private companion object {
        const val SAMPLE_TOKEN =
            "AB9zfpIM9cPZbJlLPimo5tD6dMauYqUvQdwDIKB3mOBOnh1nwz5zztz28BZ75alUCedlk2Tfe6qzogkqvHWGY9rSEQNcMugsEAuapP5WDnszLi5GLCZg2D8uK2bSJbnGocCchc5KKoE2"
    }
}
