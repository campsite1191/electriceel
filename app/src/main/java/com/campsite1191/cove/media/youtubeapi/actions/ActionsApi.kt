package com.campsite1191.cove.media.youtubeapi.actions

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.WithJsonPath
import com.campsite1191.cove.media.youtubeapi.actions.models.ActionResult
import okhttp3.RequestBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

@WithJsonPath
interface ActionsApi {
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/like/like")
    fun setLike(@Body actionQuery: RequestBody?): Call<ActionResult>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/like/removelike")
    fun removeLike(@Body actionQuery: RequestBody?): Call<ActionResult>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/like/dislike")
    fun setDislike(@Body actionQuery: RequestBody?): Call<ActionResult>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/subscription/subscribe")
    fun subscribe(@Body actionQuery: RequestBody?): Call<ActionResult>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/subscription/unsubscribe")
    fun unsubscribe(@Body actionQuery: RequestBody?): Call<ActionResult>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/history/pause_watch_history")
    fun pauseWatchHistory(@Body historyQuery: RequestBody?): Call<Void>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/history/resume_watch_history")
    fun resumeWatchHistory(@Body historyQuery: RequestBody?): Call<Void>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/history/clear_watch_history")
    fun clearWatchHistory(@Body historyQuery: RequestBody?): Call<Void>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/history/clear_search_history")
    fun clearSearchHistory(@Body historyQuery: RequestBody?): Call<Void>
}
