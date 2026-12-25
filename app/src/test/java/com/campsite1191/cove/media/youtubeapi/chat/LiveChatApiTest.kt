package com.campsite1191.cove.media.youtubeapi.chat

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.youtubeapi.chat.gen.LiveChatResult
import com.campsite1191.cove.media.youtubeapi.chat.gen.actions
import com.campsite1191.cove.media.youtubeapi.chat.gen.continuation
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.next.WatchNextApi
import com.campsite1191.cove.media.youtubeapi.next.WatchNextApiHelper
import com.campsite1191.cove.media.youtubeapi.next.gen.liveChatToken
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
@RunWith(RobolectricTestRunner::class)
class LiveChatApiTest {
    private lateinit var mLiveChatApi: LiveChatApi
    private lateinit var mWatchNextApi: WatchNextApi

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")
        ShadowLog.stream = System.out // catch Log class output
        mLiveChatApi = RetrofitHelper.create(LiveChatApi::class.java)
        mWatchNextApi = RetrofitHelper.create(WatchNextApi::class.java)
    }

    @Test
    fun testThatLiveChatResultIsNotEmpty() {
        val watchNextResult = mWatchNextApi.getWatchNextResult(WatchNextApiHelper.getWatchNextQuery(AppClient.TV, TestHelpers.VIDEO_ID_LIVE))
        val watchNext = watchNextResult.execute().body()

        val liveChatResult = getLiveChatResult(watchNext?.liveChatToken)

        assertNotNull("chat result not null", liveChatResult)
        assertNotNull("has actions", liveChatResult?.actions?.getOrNull(0))
    }

    @Test
    fun testThatLiveContinuationIsWorking() {
        val watchNextResult = mWatchNextApi.getWatchNextResult(WatchNextApiHelper.getWatchNextQuery(AppClient.TV, TestHelpers.VIDEO_ID_LIVE))
        val watchNext = watchNextResult.execute().body()

        var liveChatResult = getLiveChatResult(watchNext?.liveChatToken)
        val originContinuation = liveChatResult?.continuation?.continuation
        var timeoutMs = liveChatResult?.continuation?.timeoutMs ?: -1
        var hasNextChat = false

        // We can't reliably test live chat continuation because we don't know how often the chat is updated

        for (i in 1..6) {
            if (timeoutMs != -1) {
                Thread.sleep(timeoutMs.toLong())
                liveChatResult = getLiveChatResult(liveChatResult?.continuation?.continuation)
                timeoutMs = liveChatResult?.continuation?.timeoutMs ?: -1

                if (liveChatResult?.actions?.getOrNull(0) != null) {
                    hasNextChat = true
                    break
                }
            }
        }

        val lastContinuation = liveChatResult?.continuation?.continuation
        val notUpdatedYet = originContinuation != null && lastContinuation != null && originContinuation != lastContinuation
        assertTrue("has next chat/or chat not updated yet", hasNextChat || notUpdatedYet)
    }

    private fun getLiveChatResult(chatKey: String?): LiveChatResult? {
        if (chatKey.isNullOrEmpty()) {
            return null
        }

        val chatQuery = LiveChatApiParams.getLiveChatQuery(chatKey)
        val wrapper = mLiveChatApi.getLiveChat(chatQuery)
        return RetrofitHelper.get(wrapper)
    }
}
