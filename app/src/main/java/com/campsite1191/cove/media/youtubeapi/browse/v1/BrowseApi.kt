package com.campsite1191.cove.media.youtubeapi.browse.v1

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.WithJsonPath
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTabContinuation
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTabList
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.guide.Guide
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionContinuation
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionList
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionTabContinuation
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionTabList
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
interface BrowseApi {
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun getGridTabList(@Body browseQuery: RequestBody?): Call<GridTabList>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun continueGridTab(@Body browseQuery: RequestBody?): Call<GridTabContinuation>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun getSectionTabList(@Body browseQuery: RequestBody?): Call<SectionTabList>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun getSectionTabList(@Body browseQuery: RequestBody?, @Header("X-Goog-Visitor-Id") visitorId: String?): Call<SectionTabList>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun continueSectionTab(@Body browseQuery: RequestBody?): Call<SectionTabContinuation>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun continueSectionTab(@Body browseQuery: RequestBody?, @Header("X-Goog-Visitor-Id") visitorId: String?): Call<SectionTabContinuation>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun continueSection(@Body browseQuery: RequestBody?): Call<SectionContinuation>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun continueSection(@Body browseQuery: RequestBody?, @Header("X-Goog-Visitor-Id") visitorId: String?): Call<SectionContinuation>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun getSectionList(@Body browseQuery: RequestBody?): Call<SectionList>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun getSectionList(@Body browseQuery: RequestBody?, @Header("X-Goog-Visitor-Id") visitorId: String?): Call<SectionList>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/guide")
    fun getGuide(@Body browseQuery: RequestBody?): Call<Guide>
}
