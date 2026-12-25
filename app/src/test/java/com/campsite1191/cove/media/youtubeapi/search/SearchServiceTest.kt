package com.campsite1191.cove.media.youtubeapi.search

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper.authHeaders
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.youtubeapi.browse.BrowseApi
import com.campsite1191.cove.media.youtubeapi.browse.BrowseApiHelper
import com.campsite1191.cove.media.youtubeapi.browse.gen.suggestToken
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.search.SearchApiHelper
import com.campsite1191.cove.media.youtubeapi.search.gen.nextPageKey
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

private const val SEARCH_TEXT = "thrones season 8 trailer"
private const val SEARCH_TEXT_SPECIAL_CHAR = "What's Trending"

@org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
@RunWith(RobolectricTestRunner::class)
internal class SearchServiceTest : SearchServiceTestBase() {
    private lateinit var mSearchApi: SearchApi
    private lateinit var mSearchTagsApi: SearchTagsApi
    private lateinit var mBrowseApi: BrowseApi

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        ShadowLog.stream = System.out // catch Log class output

        mSearchApi = RetrofitHelper.create(SearchApi::class.java)
        mSearchTagsApi = RetrofitHelper.create(SearchTagsApi::class.java)
        mBrowseApi = RetrofitHelper.create(BrowseApi::class.java)

        authHeaders.put("Authorization", TestHelpers.authorizationValue)
    }

    @Test
    fun testThatSearchResultIsValid() {
        var wrapper = mSearchApi.getSearchResult(SearchApiHelper.getSearchQuery(SEARCH_TEXT), TestHelpers.authorizationValue)
        var searchResult = RetrofitHelper.get(wrapper)

        checkSearchResult(searchResult)

        wrapper = mSearchApi.getSearchResult(SearchApiHelper.getSearchQuery(SEARCH_TEXT_SPECIAL_CHAR), TestHelpers.authorizationValue)
        searchResult = RetrofitHelper.get(wrapper)

        checkSearchResult(searchResult)
    }

    @Test
    fun testThatContinuationResultIsValid() {
        val wrapper = mSearchApi.getSearchResult(SearchApiHelper.getSearchQuery(SEARCH_TEXT), TestHelpers.authorizationValue)
        val result = RetrofitHelper.get(wrapper)
        checkSearchResult(result)

        val nextPageKey = result!!.nextPageKey
        val wrapper2 = mSearchApi.continueSearchResult(SearchApiHelper.getContinuationQuery(nextPageKey))
        val result2 = RetrofitHelper.get(wrapper2)
        checkSearchResultContinuation(result2)
    }

    @Test
    fun testThatSearchTagsNotEmpty() {
        val wrapper = mSearchTagsApi.getSearchTags(
            "bc",
            suggestToken
        )
        val searchTags = RetrofitHelper.get(wrapper)

        Assert.assertNotNull("Search tags not empty", searchTags)
        Assert.assertTrue("Contains multiple tags", searchTags!!.searchTags!!.size > 3)
    }

    @Test
    fun testThatSearchTagsHistoryNotEmpty() {
        val wrapper = mSearchTagsApi.getSearchTags(
            "",
            suggestToken
        )
        val searchTags = RetrofitHelper.get(wrapper)

        Assert.assertNotNull("Search tags not empty", searchTags)
        Assert.assertTrue("Contains multiple tags", searchTags!!.searchTags!!.size > 3)
    }

    @Test
    fun testThatServiceResultNotEmpty() {
        val result = SearchServiceWrapper.getSearch("tv rain")

        Assert.assertTrue("Contains multiple sections", (result?.size ?: 0) > 0)
        Assert.assertNotNull("Contains next page key", result?.firstOrNull()?.nextPageKey)

        val continuation = SearchServiceWrapper.continueSearch(result?.firstOrNull()?.nextPageKey)

        Assert.assertNotNull("Can be continued", (continuation?.mediaItems?.size ?: 0) > 3)
    }

    @Test
    fun testThatChannelNamesAreFound() {
        // The two sides of a collaboration shown as "Sidemen and Jesser"
        val sidemen = SearchServiceWrapper.getChannelNames("Sidemen")
        val jesser = SearchServiceWrapper.getChannelNames("Jesser")

        Assert.assertTrue("Finds the channel", sidemen?.contains("Sidemen") == true)
        Assert.assertTrue("Finds the channel", jesser?.contains("Jesser") == true)
        Assert.assertTrue("Finds similar channels too", (sidemen?.size ?: 0) > 3)
    }

    private val suggestToken: String? get() {
        val guide = RetrofitHelper.get(mBrowseApi.getGuideResult(BrowseApiHelper.getGuideQuery(AppClient.TV)))
        return guide?.suggestToken
    }
}
