package com.campsite1191.cove.media.googleapi.oauth2

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.WithJsonPath
import com.campsite1191.cove.media.googlecommon.common.models.auth.AccessToken
import com.campsite1191.cove.media.googlecommon.common.models.auth.UserCode
import retrofit2.Call
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST

/**
 * https://developers.google.com/identity/protocols/oauth2/limited-input-device
 */
@WithJsonPath
internal interface OAuth2Api {
    @FormUrlEncoded
    @POST("https://oauth2.googleapis.com/device/code")
    fun getUserCode(@Field("client_id") clientId: String?, @Field("scope") scope: String?): Call<UserCode>

    /**
     * Poll Google's authorization server
     */
    @FormUrlEncoded
    @POST("https://oauth2.googleapis.com/token")
    fun getAccessToken(
        @Field("client_id") clientId: String?,
        @Field("client_secret") clientSecret: String?,
        @Field("device_code") deviceCode: String?,
        @Field("grant_type") grantType: String?,
    ): Call<AccessToken>

    @FormUrlEncoded
    @POST("https://oauth2.googleapis.com/token")
    fun updateAccessToken(
        @Field("client_id") clientId: String?,
        @Field("client_secret") clientSecret: String?,
        @Field("grant_type") grantType: String?,
        @Field("refresh_token") refreshToken: String?,
    ): Call<AccessToken>
}
