package com.campsite1191.cove.youtubeapi.videoinfo.V2

import com.campsite1191.cove.googlecommon.common.converters.regexp.WithRegExp
import com.campsite1191.cove.youtubeapi.videoinfo.models.DashInfoContent
import com.campsite1191.cove.youtubeapi.videoinfo.models.DashInfoUrl
import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Url

@WithRegExp
interface DashInfoApi {
    @GET
    fun getDashInfoUrl(@Url url: String?): Call<DashInfoUrl>

    @GET
    fun getDashInfoContent(@Url url: String?): Call<DashInfoContent>
}
