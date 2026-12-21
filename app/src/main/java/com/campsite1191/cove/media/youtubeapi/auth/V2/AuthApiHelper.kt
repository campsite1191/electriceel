package com.campsite1191.cove.media.youtubeapi.auth.V2

import com.campsite1191.cove.media.youtubeapi.common.helpers.PostDataHelper
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData

object AuthApiHelper {
    private const val USER_CODE = "{\"client_id\":\"%s\",\"device_id\":\"%s\",\"model_name\":\"%s\",\"scope\":\"%s\"}"
    private const val REFRESH_TOKEN = "{\"code\":\"%s\",\"client_id\":\"%s\",\"client_secret\":\"%s\",\"grant_type\":\"%s\"}"
    private const val ACCESS_TOKEN = "{\"refresh_token\":\"%s\",\"client_id\":\"%s\",\"client_secret\":\"%s\",\"grant_type\":\"%s\"}"
    private const val APP_SCOPE = "http://gdata.youtube.com https://www.googleapis.com/auth/youtube-paid-content"
    private const val GRANT_TYPE_DEFAULT = "http://oauth.net/grant_type/device/1.0"
    private const val GRANT_TYPE_REFRESH = "refresh_token"
    private const val MODEL_NAME = "ytlr::"

    @JvmStatic
    fun getAccountsListQuery(): String {
        return PostDataHelper.createQueryTV(
            "\"accountReadMask\":{\"returnOwner\":true,\"returnBrandAccounts\":true,\"returnPersonaAccounts\":false}"
        )
    }

    @JvmStatic
    fun getUserCodeQuery(clientId: String?): String {
        return String.format(USER_CODE, clientId, MediaServiceData.instance().getDeviceId(), MODEL_NAME, APP_SCOPE)
    }

    @JvmStatic
    fun getRefreshTokenQuery(deviceCode: String?, clientId: String?, clientSecret: String?): String {
        return String.format(REFRESH_TOKEN, deviceCode, clientId, clientSecret, GRANT_TYPE_DEFAULT)
    }

    @JvmStatic
    fun getAccessTokenQuery(refreshToken: String?, clientId: String?, clientSecret: String?): String {
        return String.format(ACCESS_TOKEN, refreshToken, clientId, clientSecret, GRANT_TYPE_REFRESH)
    }
}
