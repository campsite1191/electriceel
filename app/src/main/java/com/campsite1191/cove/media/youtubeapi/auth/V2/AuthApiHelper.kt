package com.campsite1191.cove.media.youtubeapi.auth.V2

import com.campsite1191.cove.media.googlecommon.common.converters.json.toJsonRequestBody
import com.campsite1191.cove.media.youtubeapi.common.helpers.PostDataHelper
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import okhttp3.RequestBody

object AuthApiHelper {
    private const val USER_CODE = "{\"client_id\":\"%s\",\"device_id\":\"%s\",\"model_name\":\"%s\",\"scope\":\"%s\"}"
    private const val REFRESH_TOKEN = "{\"code\":\"%s\",\"client_id\":\"%s\",\"client_secret\":\"%s\",\"grant_type\":\"%s\"}"
    private const val ACCESS_TOKEN = "{\"refresh_token\":\"%s\",\"client_id\":\"%s\",\"client_secret\":\"%s\",\"grant_type\":\"%s\"}"
    private const val APP_SCOPE = "http://gdata.youtube.com https://www.googleapis.com/auth/youtube-paid-content"
    private const val GRANT_TYPE_DEFAULT = "http://oauth.net/grant_type/device/1.0"
    private const val GRANT_TYPE_REFRESH = "refresh_token"
    private const val MODEL_NAME = "ytlr::"

    @JvmStatic
    fun getAccountsListQuery(): RequestBody {
        return PostDataHelper.createQueryTV(
            "\"accountReadMask\":{\"returnOwner\":true,\"returnBrandAccounts\":true,\"returnPersonaAccounts\":false}"
        )
    }

    @JvmStatic
    fun getUserCodeQuery(clientId: String?): RequestBody {
        return String.format(USER_CODE, clientId, MediaServiceData.instance().getDeviceId(), MODEL_NAME, APP_SCOPE).toJsonRequestBody()
    }

    @JvmStatic
    fun getRefreshTokenQuery(deviceCode: String?, clientId: String?, clientSecret: String?): RequestBody {
        return String.format(REFRESH_TOKEN, deviceCode, clientId, clientSecret, GRANT_TYPE_DEFAULT).toJsonRequestBody()
    }

    @JvmStatic
    fun getAccessTokenQuery(refreshToken: String?, clientId: String?, clientSecret: String?): RequestBody {
        return String.format(ACCESS_TOKEN, refreshToken, clientId, clientSecret, GRANT_TYPE_REFRESH).toJsonRequestBody()
    }
}
