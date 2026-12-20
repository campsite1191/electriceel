package com.campsite1191.cove.youtubeapi.block

import com.campsite1191.cove.googlecommon.common.converters.jsonpath.WithJsonPath
import com.campsite1191.cove.youtubeapi.block.data.HashedSegmentList
import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

@WithJsonPath
interface SponsorBlockApi {
    @GET(SponsorBlockApiHelper.SEGMENTS_URL + "/{hashPrefix}")
    fun getSegments(@Path("hashPrefix") hashPrefix: String?): Call<HashedSegmentList>

    @GET(SponsorBlockApiHelper.SEGMENTS_URL + "/{hashPrefix}")
    fun getSegments(
        @Path("hashPrefix") hashPrefix: String?,
        @Query(value = "categories", encoded = true) categoriesJsonArray: String?,
    ): Call<HashedSegmentList>

    @GET(SponsorBlockApiHelper.SEGMENTS_URL2 + "/{hashPrefix}")
    fun getSegments2(@Path("hashPrefix") hashPrefix: String?): Call<HashedSegmentList>

    @GET(SponsorBlockApiHelper.SEGMENTS_URL2 + "/{hashPrefix}")
    fun getSegments2(
        @Path("hashPrefix") hashPrefix: String?,
        @Query(value = "categories", encoded = true) categoriesJsonArray: String?,
    ): Call<HashedSegmentList>
}
