package com.campsite1191.cove.media.youtubeapi.auth.V1

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.WithJsonPath
import com.campsite1191.cove.media.googlecommon.common.models.auth.AccessToken
import com.campsite1191.cove.media.googlecommon.common.models.auth.UserCode
import com.campsite1191.cove.media.googlecommon.common.models.auth.info.AccountsList
import okhttp3.RequestBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

@WithJsonPath
interface AuthApi {
    @FormUrlEncoded
    @POST("https://www.youtube.com/o/oauth2/device/code")
    fun getUserCode(
        @Field("client_id") clientId: String?,
        @Field("scope") scope: String?,
    ): Call<UserCode>

    @FormUrlEncoded
    @POST("https://www.youtube.com/o/oauth2/token")
    fun getAccessToken(
        @Field("code") deviceCode: String?,
        @Field("client_id") clientId: String?,
        @Field("client_secret") clientSecret: String?,
        @Field("grant_type") grantType: String?,
    ): Call<AccessToken>

    @FormUrlEncoded
    @POST("https://www.youtube.com/o/oauth2/token")
    fun updateAccessToken(
        @Field("refresh_token") refreshToken: String?,
        @Field("client_id") clientId: String?,
        @Field("client_secret") clientSecret: String?,
        @Field("grant_type") grantType: String?,
    ): Call<AccessToken>

    @Headers("Content-Type: application/x-www-form-urlencoded")
    @POST("https://www.youtube.com/o/oauth2/token")
    fun updateAccessToken(@Body rawBody: RequestBody?): Call<AccessToken>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/account/accounts_list")
    fun getAccountsList(@Body authQuery: RequestBody?, @Header("Authorization") auth: String?): Call<AccountsList>
}
