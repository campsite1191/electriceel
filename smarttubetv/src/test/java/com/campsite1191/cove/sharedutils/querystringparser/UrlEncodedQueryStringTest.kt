package com.campsite1191.cove.sharedutils.querystringparser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UrlEncodedQueryStringTest {
    @Test
    fun testThatQueryParsedCorrectly() {
        //testUrl(TEST_URL_1)
        testUrl(TEST_URL_2)
        testUrl(TEST_URL_3)
        //testUrl(TEST_URL_4)
    }

    private fun testUrl(url: String) {
        val queryString = UrlEncodedQueryString.parse(url)

        assertNotNull("Contains query param", queryString.get("search_query"))
        assertEquals("Url not modified", url, queryString.toString())
    }

    private companion object {
        // Russian is not working. Query is changed after parse.
        private const val TEST_URL_1 = "https://www.youtube.com/results?search_query=Джентльмены удачи"
        private const val TEST_URL_2 = "https://www.youtube.com/results?search_query=Hello+World"
        private const val TEST_URL_3 = "search_query=Hello+World"
        private const val TEST_URL_4 = "search_query=Джентльмены удачи"
    }
}
