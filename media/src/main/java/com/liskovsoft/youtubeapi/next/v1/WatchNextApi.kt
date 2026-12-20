package com.liskovsoft.youtubeapi.next.v1

import com.liskovsoft.googlecommon.common.converters.jsonpath.WithJsonPath
import com.liskovsoft.youtubeapi.next.v1.result.WatchNextResult
import com.liskovsoft.youtubeapi.next.v1.result.WatchNextResultContinuation
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

/**
 * For signed users!
 */
@WithJsonPath
interface WatchNextApi {
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/next")
    fun getWatchNextResult(@Body watchNextQuery: String?): Call<WatchNextResult>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/next")
    fun continueWatchNextResult(@Body watchNextQuery: String?): Call<WatchNextResultContinuation>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/next")
    fun continueWatchNextResult(
        @Body suggestQuery: String?, @Header("X-Goog-Visitor-Id") visitorId: String?
    ): Call<WatchNextResultContinuation>
}
