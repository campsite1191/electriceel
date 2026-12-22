package com.campsite1191.cove.media.youtubeapi.videoinfo.V2

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.WithJsonPath
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfo
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfoHls
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfoReel
import okhttp3.RequestBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

@WithJsonPath
interface VideoInfoApi {
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/player")
    fun getVideoInfo(@Body videoQuery: RequestBody?, @Header("X-Goog-Visitor-Id") visitorId: String?, @Header("User-Agent") userAgent: String?,
                     @Header("X-Youtube-Client-Name") clientName: String?, @Header("X-Youtube-Client-Version") clientVersion: String?): Call<VideoInfo>

    @Headers("Content-Type: application/json")
    @POST("https://youtubei.googleapis.com/youtubei/v1/reel/reel_item_watch")
    fun getVideoInfoReel(@Body videoQuery: RequestBody?, @Header("X-Goog-Visitor-Id") visitorId: String?, @Header("User-Agent") userAgent: String?,
                         @Header("X-Youtube-Client-Name") clientName: String?, @Header("X-Youtube-Client-Version") clientVersion: String?): Call<VideoInfoReel>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/player")
    fun getVideoInfoHls(@Body videoQuery: RequestBody?, @Header("X-Goog-Visitor-Id") visitorId: String?, @Header("User-Agent") userAgent: String?,
                        @Header("X-Youtube-Client-Name") clientName: String?, @Header("X-Youtube-Client-Version") clientVersion: String?): Call<VideoInfoHls>
}
