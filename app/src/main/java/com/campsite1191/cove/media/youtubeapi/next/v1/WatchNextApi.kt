package com.campsite1191.cove.media.youtubeapi.next.v1

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.WithJsonPath
import com.campsite1191.cove.media.youtubeapi.next.v1.result.WatchNextResult
import com.campsite1191.cove.media.youtubeapi.next.v1.result.WatchNextResultContinuation
import okhttp3.RequestBody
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
    fun getWatchNextResult(@Body watchNextQuery: RequestBody?): Call<WatchNextResult>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/next")
    fun continueWatchNextResult(@Body watchNextQuery: RequestBody?): Call<WatchNextResultContinuation>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/next")
    fun continueWatchNextResult(
        @Body suggestQuery: RequestBody?, @Header("X-Goog-Visitor-Id") visitorId: String?
    ): Call<WatchNextResultContinuation>
}
