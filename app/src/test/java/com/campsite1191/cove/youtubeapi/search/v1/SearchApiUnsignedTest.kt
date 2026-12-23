package com.campsite1191.cove.media.youtubeapi.search.v1

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.locale.LocaleManager
import com.campsite1191.cove.media.youtubeapi.common.models.V2.TileItem
import com.campsite1191.cove.media.youtubeapi.search.SearchApiHelper
import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchResult
import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchResultContinuation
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
class SearchApiUnsignedTest : SearchApiTestBase() {
    private lateinit var mSearchApi: SearchApi

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        ShadowLog.stream = System.out // catch Log class output

        mSearchApi = RetrofitHelper.create(SearchApi::class.java)
    }

    @Test
    fun testThatSearchResultIsValid() {
        var wrapper: Call<SearchResult> = mSearchApi.getSearchResult(SearchApiHelper.getSearchQuery(SEARCH_TEXT))
        var searchResult = RetrofitHelper.get(wrapper)

        checkSearchResult(searchResult)

        wrapper = mSearchApi.getSearchResult(SearchApiHelper.getSearchQuery(SEARCH_TEXT_SPECIAL_CHAR))
        searchResult = RetrofitHelper.get(wrapper)

        checkSearchResult(searchResult)
    }

    @Test
    fun testThatContinuationResultIsValid() {
        val wrapper: Call<SearchResult> = mSearchApi.getSearchResult(SearchApiHelper.getSearchQuery(SEARCH_TEXT))
        val result = RetrofitHelper.get(wrapper)
        checkSearchResult(result)

        val nextPageKey = result!!.getNextPageKey()
        val wrapper2: Call<SearchResultContinuation> = mSearchApi.continueSearchResult(SearchApiHelper.getContinuationQuery(nextPageKey))
        val result2 = RetrofitHelper.get(wrapper2)
        checkSearchResultContinuation(result2)
    }

    @Test
    fun testThatResultContainsMultipleItems() {
        val wrapper = mSearchApi.getSearchResult(SearchApiHelper.getSearchQuery(SEARCH_TEXT_2))
        val searchResult = RetrofitHelper.get(wrapper)!!

        assertTrue("Contains multiple items", searchResult.getItemWrappers()!!.size > 5)

        checkSearchResultTileItem(searchResult.getItemWrappers()!![0].getTileItem())
    }

    @Test
    fun testThatResultContainsMultipleRows() {
        val wrapper = mSearchApi.getSearchResult(SearchApiHelper.getSearchQuery(SEARCH_TEXT_2))
        val searchResult = RetrofitHelper.get(wrapper)!!

        assertTrue("Contains multiple rows", searchResult.getSections()!!.size > 1)

        checkSearchResultTileItem(searchResult.getSections()!![0].getItemWrappers()!![0].getTileItem())
    }

    @Test
    fun testThatSearchResultIsProperlyLocalized() {
        LocaleManager.instance().setLanguage("en")

        var wrapper = mSearchApi.getSearchResult(SearchApiHelper.getSearchQuery(SEARCH_TEXT_2))
        var searchResult = RetrofitHelper.get(wrapper)

        var item: TileItem = searchResult!!.getItemWrappers()!![0].getTileItem()!!

        assertTrue(
            "Contains english localization",
            item.getViewCountText()!!.toString().contains("views") || item.getViewCountText()!!.toString().contains("subscribers")
        )

        LocaleManager.instance().setLanguage("ru")

        wrapper = mSearchApi.getSearchResult(SearchApiHelper.getSearchQuery(SEARCH_TEXT_2))
        searchResult = RetrofitHelper.get(wrapper)

        item = searchResult!!.getItemWrappers()!![0].getTileItem()!!

        assertTrue(
            "Contains russian localization",
            item.getViewCountText()!!.toString().contains("просмотров") || item.getViewCountText()!!.toString().contains("подписчиков")
        )
    }

    private companion object {
        const val SEARCH_TEXT = "thrones season 8 trailer"
        const val SEARCH_TEXT_2 = "miley cyrus"
        const val SEARCH_TEXT_SPECIAL_CHAR = "What's Trending"
    }
}
