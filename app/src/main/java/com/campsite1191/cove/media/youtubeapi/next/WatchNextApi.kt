package com.campsite1191.cove.media.youtubeapi.next

import com.campsite1191.cove.media.googlecommon.common.converters.json.WithJson
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.next.gen.DislikesResult
import com.campsite1191.cove.media.youtubeapi.next.gen.UnlocalizedTitleResult
import com.campsite1191.cove.media.youtubeapi.next.gen.WatchNextResult
import com.campsite1191.cove.media.youtubeapi.next.gen.WatchNextResultContinuation
import retrofit2.Call
import retrofit2.http.*
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Query

@WithJson
internal interface WatchNextApi {
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/next")
    fun getWatchNextResult(@Body watchNextQuery: InnertubeRequest): Call<WatchNextResult?>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/next")
    fun getWatchNextResult(@Body watchNextQuery: InnertubeRequest, @Header("X-Goog-Visitor-Id") visitorId: String): Call<WatchNextResult?>

    /**
     * With the client's name and version in headers, as the TV /player is asked (see NextRefusalProbes)
     */
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/next")
    fun getWatchNextResult(
        @Body watchNextQuery: InnertubeRequest,
        @Header("X-Goog-Visitor-Id") visitorId: String?,
        @Header("X-Youtube-Client-Name") clientName: String?,
        @Header("X-Youtube-Client-Version") clientVersion: String?
    ): Call<WatchNextResult?>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/next")
    fun continueWatchNextResult(@Body watchNextQuery: InnertubeRequest): Call<WatchNextResultContinuation?>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/next")
    fun continueWatchNextResult(@Body watchNextQuery: InnertubeRequest, @Header("X-Goog-Visitor-Id") visitorId: String): Call<WatchNextResultContinuation?>

    @GET("https://returnyoutubedislikeapi.com/votes")
    fun getDislikes(@Query("videoId") videoId: String): Call<DislikesResult?>

    @GET("https://www.youtube.com/oembed")
    fun getUnlocalizedTitle(@Query("url") url: String): Call<UnlocalizedTitleResult?>
}
