package com.campsite1191.cove.media.youtubeapi.videoinfo.V1

import com.campsite1191.cove.media.googlecommon.common.converters.querystring.WithQueryString
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppConstants
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.VideoInfo
import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * NOTE: html5=1 is required. Otherwise you'll get 404 error "This is not a P3P policy!"<br></br>
 * Unlock Gemini Man 4K: https://www.youtube.com/get_video_info?ps=leanback&el=leanback&eurl=https%3A%2F%2Fwww.youtube.com%2Ftv<br></br>
 * Unlock age restricted videos: https://www.youtube.com/get_video_info?ps=default&eurl=https%3A%2F%2Fwww.youtube.com%2Ftv
 */
@WithQueryString
interface VideoInfoApiSigned {
    // Unused method. sts - ???
    @GET(AppConstants.GET_VIDEO_INFO_OLD)
    fun getVideoInfo(@Query("video_id") videoId: String?, @Query("access_token") token: String?, @Query("hl") lang: String?,
                     @Query("sts") sts: String?, @Query("cver") clientVersion: String?): Call<VideoInfo>

    // Unused method
    @GET(AppConstants.GET_VIDEO_INFO_OLD)
    fun getVideoInfo(@Query("video_id") videoId: String?, @Query("access_token") token: String?, @Query("hl") lang: String?,
                     @Query("cver") clientVersion: String?): Call<VideoInfo>

    /**
     * Unlock live hls streams
     */
    @GET(AppConstants.GET_VIDEO_INFO_OLD)
    fun getVideoInfoHls(@Query("video_id") videoId: String?, @Query("access_token") token: String?, @Query("hl") lang: String?,
                        @Query("cver") clientVersion: String?): Call<VideoInfo>

    /**
     * Unlock age restricted videos
     */
    @GET(AppConstants.GET_VIDEO_INFO_OLD2)
    fun getVideoInfoRestricted(@Query("video_id") videoId: String?, @Query("access_token") token: String?, @Query("hl") lang: String?,
                               @Query("cver") clientVersion: String?): Call<VideoInfo>

    /**
     * Unlock personal videos: `c=TVHTML5&cver=7.20201103.00.00`<br></br>
     */
    @GET(AppConstants.GET_VIDEO_INFO_OLD)
    fun getVideoInfoRegular(@Query("video_id") videoId: String?, @Query("access_token") token: String?, @Query("hl") lang: String?,
                            @Query("cver") clientVersion: String?): Call<VideoInfo>
}
