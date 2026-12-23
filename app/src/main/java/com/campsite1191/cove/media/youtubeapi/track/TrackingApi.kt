package com.campsite1191.cove.media.youtubeapi.track

import com.campsite1191.cove.media.googlecommon.common.converters.json.WithJson
import com.campsite1191.cove.media.youtubeapi.track.models.WatchTimeEmptyResult
import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Query

@WithJson
interface TrackingApi {
    /**
     * LONG (Marks exact time)<br/>
     * Only creates watch record. This method doesn't update watch time!<br/>
     * Minimal watch record url:<br/>
     * https://www.youtube.com/api/stats/playback?ns=yt&cpn=gTdSeB6WpIvUxxnP&docid=AgqZaq_IQ8k&ver=2&cmt=71.572&ei=90Q5X5-bOIGZ7ATGuabYAQ&final=1&len=671.0&vm=CAEQARgEKiB1bnk3SDdPbWtzNlMtcXhfMFlWdjc2Sk5sTm13V19JWjoyQUdiNlo4UDVweWd4ZjMxY1F0S3dmVTdHM2ZYUjJ1Yk02ZjQ3Z3B1c3A4U1lzX0lMbXc
     */
    @GET("https://www.youtube.com/api/stats/playback?ns=yt&ver=2")
    fun createWatchRecord(
        @Query("docid") videoId: String?, // Video Id
        @Query("len") lengthSec: Float, // e.g. 526.91
        @Query("cmt") watchStartSec: Float, // e.g. 119.405
        @Query("cpn") clientPlaybackNonce: String?, // Client Playback Nonce, unique hash code for each query (see AppService)
        @Query("ei") eventId: String?, // Event Id, ei param from get_video_info
        // Visitor Monitoring?, vm param from get_video_info
        @Query("vm") vm: String?,
        // New param. Mandatory.
        @Query("of") of: String?
    ): Call<WatchTimeEmptyResult>

    /**
     * SHORT (Marks as fully watched)<br/>
     * Only creates watch record. This method doesn't update watch time!<br/>
     * Minimal watch record url:<br/>
     * https://www.youtube.com/api/stats/playback?ns=yt&cpn=gTdSeB6WpIvUxxnP&docid=AgqZaq_IQ8k&ver=2&cmt=71.572&ei=90Q5X5-bOIGZ7ATGuabYAQ&final=1&len=671.0&vm=CAEQARgEKiB1bnk3SDdPbWtzNlMtcXhfMFlWdjc2Sk5sTm13V19JWjoyQUdiNlo4UDVweWd4ZjMxY1F0S3dmVTdHM2ZYUjJ1Yk02ZjQ3Z3B1c3A4U1lzX0lMbXc
     */
    @GET("https://www.youtube.com/api/stats/playback?ns=yt&ver=2&final=1")
    fun createWatchRecordShort(
        @Query("docid") videoId: String?, // Video Id
        @Query("cpn") clientPlaybackNonce: String?, // Client Playback Nonce, unique hash code for each query (see AppService)
        @Query("ei") eventId: String?, // Event Id, ei param from get_video_info
        // Visitor Monitoring?, vm param from get_video_info
        @Query("vm") vm: String?,
        // New param. Mandatory.
        @Query("of") of: String?
    ): Call<WatchTimeEmptyResult>

    /**
     * LONG (Marks exact time)<br/>
     * Updates watch time. Doesn't work as standalone method!<br/>
     * In order to work it should be invoked after {@link #createWatchRecordShort}<br/>
     * Minimal watch time url:<br/>
     * https://www.youtube.com/api/stats/watchtime?ns=yt&cpn=gTdSeB6WpIvUxxnP&docid=AgqZaq_IQ8k&ver=2&cmt=71.572&ei=90Q5X5-bOIGZ7ATGuabYAQ&final=1&len=671.0&st=71.572&et=71.572<br/>
     * Each ends the session (final=1): the player request carries the cpn, and for such a playback YouTube keeps the resume position
     * only of a ping that ends it. Without it, nothing or an earlier ping's position was kept. A later one still moves the position.
     */
    @GET("https://www.youtube.com/api/stats/watchtime?ns=yt&ver=2&final=1")
    fun updateWatchTime(
        @Query("docid") videoId: String?, // Video Id
        @Query("len") lengthSec: Float, // e.g. 526.91
        @Query("st") jumpFromToSec: Float, // e.g. 0,119.405 or 119.405
        @Query("et") jumpFromToSecAlt: Float, // e.g. 0,119.405 or 119.405
        @Query("cmt") jumpFromToSecAlt2: Float, // e.g. 119.405
        @Query("cpn") clientPlaybackNonce: String?, // Client Playback Nonce, unique hash code for each query (see AppService)
        @Query("ei") eventId: String?, // Event Id, ei param from get_video_info
        // Visitor Monitoring?, vm param from get_video_info
        @Query("vm") vm: String?,
        // New param. Mandatory.
        @Query("of") of: String?
    ): Call<WatchTimeEmptyResult>

    /**
     * SHORT (Marks as fully watched)<br/>
     * Updates watch time. Doesn't work as standalone method!<br/>
     * In order to work it should be invoked after {@link #createWatchRecordShort}<br/>
     * Minimal watch time url:<br/>
     * https://www.youtube.com/api/stats/watchtime?ns=yt&cpn=gTdSeB6WpIvUxxnP&docid=AgqZaq_IQ8k&ver=2&cmt=71.572&ei=90Q5X5-bOIGZ7ATGuabYAQ&final=1&len=671.0&st=71.572&et=71.572
     */
    @GET("https://www.youtube.com/api/stats/watchtime?ns=yt&ver=2&final=1")
    fun updateWatchTimeShort(
        @Query("docid") videoId: String?, // Video Id
        @Query("st") jumpFromToSec: Float, // e.g. 0,119.405 or 119.405
        @Query("et") jumpFromToSecAlt: Float, // e.g. 0,119.405 or 119.405
        @Query("cpn") clientPlaybackNonce: String?, // Client Playback Nonce, unique hash code for each query (see AppService)
        @Query("ei") eventId: String?, // Event Id, ei param from get_video_info
        // Visitor Monitoring?, vm param from get_video_info
        @Query("vm") vm: String?,
        // New param. Mandatory.
        @Query("of") of: String?
    ): Call<WatchTimeEmptyResult>
}
