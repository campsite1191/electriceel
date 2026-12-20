package com.liskovsoft.youtubeapi.videoinfo.V2

import com.liskovsoft.googlecommon.common.converters.regexp.WithRegExp
import com.liskovsoft.youtubeapi.videoinfo.models.DashInfoContent
import com.liskovsoft.youtubeapi.videoinfo.models.DashInfoUrl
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
