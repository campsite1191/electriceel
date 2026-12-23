package com.campsite1191.cove.media.youtubeapi.search.v1

import com.campsite1191.cove.media.googlecommon.common.converters.json.WithJson
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest

import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchResult
import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchResultContinuation
import com.campsite1191.cove.media.youtubeapi.search.v1.models.SearchTags
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Query

@WithJson
interface SearchApi {
    companion object {
        const val TAGS_URL = "https://clients1.google.com/complete/search?client=youtube-lr&ds=yt&xhr=t&oe=utf-8&xssi=t"
        const val SEARCH_URL = "https://www.youtube.com/youtubei/v1/search"
    }

    @Headers("Content-Type: application/json")
    @POST(SEARCH_URL)
    fun getSearchResult(@Body searchQuery: InnertubeRequest): Call<SearchResult>

    @Headers("Content-Type: application/json")
    @POST(SEARCH_URL)
    fun getSearchResult(@Body searchQuery: InnertubeRequest, @Header("X-Goog-Visitor-Id") visitorId: String?): Call<SearchResult>

    @Headers("Content-Type: application/json")
    @POST(SEARCH_URL)
    fun continueSearchResult(@Body searchQuery: InnertubeRequest): Call<SearchResultContinuation>

    @GET(TAGS_URL + "&hl=en&gl=us")
    fun getSearchTags(@Query("q") searchQuery: String?, @Query("tok") suggestToken: String?): Call<SearchTags>

    @GET(TAGS_URL)
    fun getSearchTags(
        @Query("q") searchQuery: String?,
        @Query("tok") suggestToken: String?,
        @Query("gl") country: String?,
        @Query("hl") language: String?
    ): Call<SearchTags>

    @GET(TAGS_URL)
    fun getSearchTags(
        @Query("q") searchQuery: String?,
        @Query("tok") suggestToken: String?,
        @Query("gl") country: String?,
        @Query("hl") language: String?,
        @Header("X-Goog-Visitor-Id") visitorId: String?
    ): Call<SearchTags>
}
