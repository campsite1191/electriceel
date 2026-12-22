package com.campsite1191.cove.media.youtubeapi.feedback

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.WithJsonPath
import com.campsite1191.cove.media.youtubeapi.feedback.models.FeedbackResponse
import okhttp3.RequestBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

/**
 * For signed users!
 */
@WithJsonPath
interface FeedbackApi {
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/feedback")
    fun setNotInterested(@Body feedbackQuery: RequestBody?): Call<FeedbackResponse>
}
