package com.campsite1191.cove.media.youtubeapi.browse.v1

import com.campsite1191.cove.media.googlecommon.common.converters.json.WithJson
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest

import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTabContinuation
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTabList
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.guide.Guide
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionContinuation
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionList
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionTabContinuation
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionTabList
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

/**
 * For signed users!
 */
@WithJson
interface BrowseApi {
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun getGridTabList(@Body browseQuery: InnertubeRequest): Call<GridTabList>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun continueGridTab(@Body browseQuery: InnertubeRequest): Call<GridTabContinuation>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun getSectionTabList(@Body browseQuery: InnertubeRequest): Call<SectionTabList>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun getSectionTabList(@Body browseQuery: InnertubeRequest, @Header("X-Goog-Visitor-Id") visitorId: String?): Call<SectionTabList>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun continueSectionTab(@Body browseQuery: InnertubeRequest): Call<SectionTabContinuation>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun continueSectionTab(@Body browseQuery: InnertubeRequest, @Header("X-Goog-Visitor-Id") visitorId: String?): Call<SectionTabContinuation>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun continueSection(@Body browseQuery: InnertubeRequest): Call<SectionContinuation>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun continueSection(@Body browseQuery: InnertubeRequest, @Header("X-Goog-Visitor-Id") visitorId: String?): Call<SectionContinuation>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun getSectionList(@Body browseQuery: InnertubeRequest): Call<SectionList>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/browse")
    fun getSectionList(@Body browseQuery: InnertubeRequest, @Header("X-Goog-Visitor-Id") visitorId: String?): Call<SectionList>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/guide")
    fun getGuide(@Body browseQuery: InnertubeRequest): Call<Guide>
}
