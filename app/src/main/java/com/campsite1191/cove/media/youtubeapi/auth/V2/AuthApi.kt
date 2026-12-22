package com.campsite1191.cove.media.youtubeapi.auth.V2

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.WithJsonPath
import com.campsite1191.cove.media.googlecommon.common.models.auth.AccessToken
import com.campsite1191.cove.media.googlecommon.common.models.auth.UserCode
import com.campsite1191.cove.media.googlecommon.common.models.auth.info.AccountsList
import okhttp3.RequestBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

@WithJsonPath
interface AuthApi {
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/o/oauth2/device/code")
    fun getUserCode(@Body authQuery: RequestBody?): Call<UserCode>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/o/oauth2/token")
    fun getAccessToken(@Body authQuery: RequestBody?): Call<AccessToken>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/o/oauth2/token")
    fun updateAccessToken(@Body authQuery: RequestBody?): Call<AccessToken>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/account/accounts_list")
    fun getAccountsList(@Body authQuery: RequestBody?): Call<AccountsList>
}
