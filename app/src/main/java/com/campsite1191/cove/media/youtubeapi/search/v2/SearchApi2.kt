package com.campsite1191.cove.media.youtubeapi.search.v2

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.WithJsonPath
import com.campsite1191.cove.media.youtubeapi.search.v2.gen.SearchTags
import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query
import retrofit2.http.Url

@WithJsonPath
internal interface SearchApi2 {
    companion object {
        const val TAGS_URL = "https://clients1.google.com/complete/search?client=youtube-lr&ds=yt&xhr=t&oe=utf-8&xssi=t"

        /**
         * Base of the delete links of the search history tags (see SearchTags#getDeleteUrls), signed in as the tags are
         */
        const val DELETE_URL_BASE = "https://clients1.google.com"
    }

    /**
     * Removes a search from the account's search history
     */
    @GET
    fun deleteSearchTag(@Url deleteUrl: String?): Call<Void>

    @GET(TAGS_URL + "&hl=en&gl=us")
    fun getSearchTags(@Query("q") searchQuery: String?, @Query("tok") suggestToken: String?): Call<SearchTags?>

    @GET(TAGS_URL)
    fun getSearchTags(
        @Query("q") searchQuery: String?,
        @Query("tok") suggestToken: String?,
        @Query("gl") country: String?,
        @Query("hl") language: String?
    ): Call<SearchTags?>

    @GET(TAGS_URL)
    fun getSearchTags(
        @Query("q") searchQuery: String?,
        @Query("tok") suggestToken: String?,
        @Query("gl") country: String?,
        @Query("hl") language: String?,
        @Header("X-Goog-Visitor-Id") visitorId: String?
    ): Call<SearchTags?>
}
