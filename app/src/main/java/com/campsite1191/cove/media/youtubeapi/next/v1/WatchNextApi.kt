package com.campsite1191.cove.media.youtubeapi.next.v1

import com.campsite1191.cove.media.googlecommon.common.converters.json.WithJson
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest

import com.campsite1191.cove.media.youtubeapi.next.v1.result.WatchNextResult
import com.campsite1191.cove.media.youtubeapi.next.v1.result.WatchNextResultContinuation
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

/**
 * For signed users!
 */
@WithJson
interface WatchNextApi {
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/next")
    fun getWatchNextResult(@Body watchNextQuery: InnertubeRequest): Call<WatchNextResult>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/next")
    fun continueWatchNextResult(@Body watchNextQuery: InnertubeRequest): Call<WatchNextResultContinuation>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/next")
    fun continueWatchNextResult(
        @Body suggestQuery: InnertubeRequest, @Header("X-Goog-Visitor-Id") visitorId: String?
    ): Call<WatchNextResultContinuation>
}
