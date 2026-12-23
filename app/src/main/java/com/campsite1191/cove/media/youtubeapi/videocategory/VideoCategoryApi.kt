package com.campsite1191.cove.media.youtubeapi.videocategory

import com.campsite1191.cove.media.googlecommon.common.converters.json.WithJson
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

@WithJson
internal interface VideoCategoryApi {
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/player")
    fun getVideoCategory(
        @Body query: InnertubeRequest,
        @Header("X-Goog-Visitor-Id") visitorId: String?,
        @Header("User-Agent") userAgent: String,
        @Header("X-Youtube-Client-Name") clientName: String?,
        @Header("X-Youtube-Client-Version") clientVersion: String
    ): Call<VideoCategoryResult?>
}
