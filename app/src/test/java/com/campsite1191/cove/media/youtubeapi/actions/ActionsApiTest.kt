package com.campsite1191.cove.media.youtubeapi.actions

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.youtubeapi.actions.models.ActionResult
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import retrofit2.Call

@org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
@RunWith(RobolectricTestRunner::class)
class ActionsApiTest {
    private lateinit var mActionsManager: ActionsApi

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        ShadowLog.stream = System.out // catch Log class output

        mActionsManager = RetrofitHelper.create(ActionsApi::class.java)

        RetrofitOkHttpHelper.disableCompression = true
        RetrofitOkHttpHelper.authHeaders["Authorization"] = TestHelpers.authorizationValue
    }

    @Test
    fun testThatLikeIsWorking() {
        testThatLikeIsWorking(TestHelpers.VIDEO_ID_3)
        testThatLikeIsWorking(TestHelpers.VIDEO_ID_CAPTIONS)
    }

    @Ignore("Error 429, Resource has been exhausted (e.g. check quota)")
    @Test
    fun testThatSubscribeIsWorking() {
        // Error 429, Resource has been exhausted (e.g. check quota)
        // Thread.sleep(10_000);

        testThatSubscribeIsWorking(TestHelpers.CHANNEL_ID_UNSUBSCRIBED)
    }

    private fun testThatLikeIsWorking(videoId: String) {
        val wrapper: Call<ActionResult> =
            mActionsManager.updateLike(ActionsApiHelper.getLikeActionQuery(videoId))

        val actionResult: ActionResult? = RetrofitHelper.get(wrapper)
        assertNotNull("Like result not null", actionResult)
    }

    private fun testThatSubscribeIsWorking(channelId: String) {
        val wrapper: Call<ActionResult> =
            mActionsManager.subscribe(ActionsApiHelper.getSubscribeActionQuery(channelId, null))

        val actionResult: ActionResult? = RetrofitHelper.get(wrapper)
        assertNotNull("Subscribe result not null", actionResult)
    }
}
