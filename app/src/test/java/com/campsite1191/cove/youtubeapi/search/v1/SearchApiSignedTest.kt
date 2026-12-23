package com.campsite1191.cove.media.youtubeapi.search.v1

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.youtubeapi.browse.v1.BrowseService
import com.campsite1191.cove.media.youtubeapi.search.SearchApiHelper
import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchResult
import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchResultContinuation
import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchTags
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import retrofit2.Call

@Ignore("Search v1 not used")
@RunWith(RobolectricTestRunner::class)
class SearchApiSignedTest : SearchApiTestBase() {
    private lateinit var mSearchManagerSigned: SearchApi
    private lateinit var mBrowseServiceSigned: BrowseService

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        ShadowLog.stream = System.out // catch Log class output

        mSearchManagerSigned = RetrofitHelper.create(SearchApi::class.java)
        mBrowseServiceSigned = BrowseService.instance()

        RetrofitOkHttpHelper.authHeaders["Authorization"] = TestHelpers.getAuthorization()
    }

    @Test
    fun testThatSearchResultIsValid() {
        var wrapper: Call<SearchResult> =
            mSearchManagerSigned.getSearchResult(SearchApiHelper.getSearchQuery(SEARCH_TEXT), TestHelpers.getAuthorization())
        var searchResult = RetrofitHelper.get(wrapper)

        checkSearchResult(searchResult)

        wrapper = mSearchManagerSigned.getSearchResult(
            SearchApiHelper.getSearchQuery(SEARCH_TEXT_SPECIAL_CHAR),
            TestHelpers.getAuthorization()
        )
        searchResult = RetrofitHelper.get(wrapper)

        checkSearchResult(searchResult)
    }

    @Test
    fun testThatContinuationResultIsValid() {
        val wrapper: Call<SearchResult> =
            mSearchManagerSigned.getSearchResult(SearchApiHelper.getSearchQuery(SEARCH_TEXT), TestHelpers.getAuthorization())
        val result = RetrofitHelper.get(wrapper)
        checkSearchResult(result)

        val nextPageKey = result!!.getNextPageKey()
        val wrapper2 = mSearchManagerSigned.continueSearchResult(SearchApiHelper.getContinuationQuery(nextPageKey))
        val result2 = RetrofitHelper.get(wrapper2)
        checkSearchResultContinuation(result2)
    }

    @Test
    fun testThatSearchTagsNotEmpty() {
        val wrapper = mSearchManagerSigned.getSearchTags(
            "bc",
            mBrowseServiceSigned.getSuggestToken()
        )
        val searchTags = RetrofitHelper.get(wrapper)!!

        assertNotNull("Search tags not empty", searchTags)
        assertTrue("Contains multiple tags", searchTags.getSearchTags()!!.size > 3)
    }

    @Test
    fun testThatSearchTagsHistoryNotEmpty() {
        val wrapper = mSearchManagerSigned.getSearchTags(
            "",
            mBrowseServiceSigned.getSuggestToken()
        )
        val searchTags = RetrofitHelper.get(wrapper)!!

        assertNotNull("Search tags not empty", searchTags)
        assertTrue("Contains multiple tags", searchTags.getSearchTags()!!.size > 3)
    }

    private companion object {
        const val SEARCH_TEXT = "thrones season 8 trailer"
        const val SEARCH_TEXT_SPECIAL_CHAR = "What's Trending"
    }
}
