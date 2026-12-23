package com.campsite1191.cove.media.youtubeapi.auth.V2

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeAccountReadMask
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.common.helpers.innertubeRequest
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OAuthUserCodeRequest(
    @SerialName("client_id") val clientId: String? = null,
    @SerialName("device_id") val deviceId: String? = null,
    @SerialName("model_name") val modelName: String,
    val scope: String
)

@Serializable
data class OAuthRefreshTokenRequest(
    val code: String? = null,
    @SerialName("client_id") val clientId: String? = null,
    @SerialName("client_secret") val clientSecret: String? = null,
    @SerialName("grant_type") val grantType: String
)

@Serializable
data class OAuthAccessTokenRequest(
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("client_id") val clientId: String? = null,
    @SerialName("client_secret") val clientSecret: String? = null,
    @SerialName("grant_type") val grantType: String
)

object AuthApiHelper {
    private const val APP_SCOPE = "http://gdata.youtube.com https://www.googleapis.com/auth/youtube-paid-content"
    private const val GRANT_TYPE_DEFAULT = "http://oauth.net/grant_type/device/1.0"
    private const val GRANT_TYPE_REFRESH = "refresh_token"
    private const val MODEL_NAME = "ytlr::"

    @JvmStatic
    fun getAccountsListQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) {
        accountReadMask = InnertubeAccountReadMask(
            returnOwner = true,
            returnBrandAccounts = true,
            returnPersonaAccounts = false
        )
    }

    @JvmStatic
    fun getUserCodeQuery(clientId: String?): OAuthUserCodeRequest = OAuthUserCodeRequest(
        clientId = clientId,
        deviceId = MediaServiceData.instance().getDeviceId(),
        modelName = MODEL_NAME,
        scope = APP_SCOPE
    )

    @JvmStatic
    fun getRefreshTokenQuery(deviceCode: String?, clientId: String?, clientSecret: String?): OAuthRefreshTokenRequest =
        OAuthRefreshTokenRequest(
            code = deviceCode,
            clientId = clientId,
            clientSecret = clientSecret,
            grantType = GRANT_TYPE_DEFAULT
        )

    @JvmStatic
    fun getAccessTokenQuery(refreshToken: String?, clientId: String?, clientSecret: String?): OAuthAccessTokenRequest =
        OAuthAccessTokenRequest(
            refreshToken = refreshToken,
            clientId = clientId,
            clientSecret = clientSecret,
            grantType = GRANT_TYPE_REFRESH
        )
}
