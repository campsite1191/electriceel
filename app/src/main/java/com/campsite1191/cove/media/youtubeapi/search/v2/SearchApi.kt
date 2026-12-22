package com.campsite1191.cove.media.youtubeapi.search.v2

import com.campsite1191.cove.media.googlecommon.common.converters.json.WithJson
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.WatchNextResultContinuation
import com.campsite1191.cove.media.youtubeapi.search.v2.gen.SearchResult
import okhttp3.RequestBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

@WithJson
internal interface SearchApi {
    companion object {
        const val SEARCH_URL = "https://www.youtube.com/youtubei/v1/search"
    }

    @Headers("Content-Type: application/json")
    @POST(SEARCH_URL)
    fun getSearchResult(@Body searchQuery: RequestBody?): Call<SearchResult?>

    @Headers("Content-Type: application/json")
    @POST(SEARCH_URL)
    fun getSearchResult(@Body searchQuery: RequestBody?, @Header("X-Goog-Visitor-Id") visitorId: String?): Call<SearchResult?>

    @Headers("Content-Type: application/json")
    @POST(SEARCH_URL)
    fun continueSearchResult(@Body searchQuery: RequestBody?): Call<WatchNextResultContinuation?>
}
