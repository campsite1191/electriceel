package com.campsite1191.cove.media.youtubeapi.next.v1

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.googlecommon.common.locale.LocaleManager
import com.campsite1191.cove.media.youtubeapi.browse.v1.BrowseApiHelper
import com.campsite1191.cove.media.youtubeapi.next.v1.result.WatchNextResult
import com.campsite1191.cove.media.youtubeapi.next.v1.result.WatchNextResultContinuation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import retrofit2.Call

@Ignore("Old api")
@RunWith(RobolectricTestRunner::class)
class WatchNextApiUnsignedTest : WatchNextManagerTestBase() {
    private lateinit var mManager: WatchNextApi

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        ShadowLog.stream = System.out // catch Log class output

        mManager = RetrofitHelper.create(WatchNextApi::class.java)
    }

    @Test
    fun testThatWatchNextContainsAllRequiredFields() {
        checkWatchNextResultFields(getWatchNextResult())
    }

    @Test
    fun testThatResultProperlyLocalized() {
        LocaleManager.instance().setLanguage("en")

        var watchNextResult = getWatchNextResult()

        var firstSuggesting = watchNextResult!!.getSuggestedSections()!![0]

        assertEquals("Suggestion title is localized to english", "Suggestions", firstSuggesting.getTitle())

        LocaleManager.instance().setLanguage("ru")

        watchNextResult = getWatchNextResult()

        firstSuggesting = watchNextResult!!.getSuggestedSections()!![0]

        assertEquals("Suggestion title is localized to russian", "Рекомендации", firstSuggesting.getTitle())
    }

    @Test
    fun testThatWatchNextRowsCouldBeContinued() {
        val watchNextResult = getWatchNextResult()

        val rootNextPageKey = watchNextResult!!.getSuggestedSections()!![0].getNextPageKey()

        assertNotNull("Root contains next key", rootNextPageKey)

        val continuation = continueWatchNext(rootNextPageKey)

        val nextPageKey = continuation!!.getNextPageKey()

        assertNotNull("Continuations contains next key", nextPageKey)
    }

    private fun continueWatchNext(nextPageKey: String?): WatchNextResultContinuation? {
        val wrapper: Call<WatchNextResultContinuation> =
            mManager.continueWatchNextResult(BrowseApiHelper.getContinuationQuery(nextPageKey))

        return RetrofitHelper.get(wrapper)
    }

    private fun getWatchNextResult(): WatchNextResult? {
        val wrapper: Call<WatchNextResult> =
            mManager.getWatchNextResult(WatchNextApiHelper.getWatchNextQuery(TestHelpers.VIDEO_ID_CAPTIONS))
        return RetrofitHelper.get(wrapper)
    }
}
