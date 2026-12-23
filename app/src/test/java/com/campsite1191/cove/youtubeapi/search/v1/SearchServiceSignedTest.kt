package com.campsite1191.cove.media.youtubeapi.search.v1

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@Ignore("Search v1 not used")
@RunWith(RobolectricTestRunner::class)
class SearchServiceSignedTest {
    private lateinit var mService: SearchService

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        ShadowLog.stream = System.out // catch Log class output

        mService = SearchService()

        RetrofitOkHttpHelper.authHeaders["Authorization"] = TestHelpers.getAuthorization()
    }

    @Test
    fun testSearchNotEmpty() {
        val searchResult = mService.getSearch("any search text")
        assertTrue("search not empty?", searchResult!!.getItemWrappers()!!.size != 0)

        val nextSearchResult = mService.continueSearch(searchResult.getNextPageKey())
        assertTrue("next search not empty?", nextSearchResult!!.getItemWrappers()!!.size != 0)
    }

    @Test
    fun testThatSearchTagsNotEmpty() {
        val searchTags = mService.getSearchTags("")

        assertTrue("search tags not empty?", searchTags != null && searchTags.isNotEmpty())
    }
}
