package com.campsite1191.cove.media.youtubeapi.auth.V1

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeAccountReadMask
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.common.helpers.innertubeRequest

object AuthApiHelper {
    private const val APP_SCOPE =
        "https://www.googleapis.com/auth/youtube https://www.googleapis.com/auth/youtube-paid-content"
    private const val GRANT_TYPE_DEFAULT = "http://oauth.net/grant_type/device/1.0"
    private const val GRANT_TYPE_REFRESH = "refresh_token"

    @JvmStatic
    fun getAppScope(): String {
        return APP_SCOPE
    }

    @JvmStatic
    fun getAccessGrantType(): String {
        return GRANT_TYPE_DEFAULT
    }

    @JvmStatic
    fun getRefreshGrantType(): String {
        return GRANT_TYPE_REFRESH
    }

    @JvmStatic
    fun getAccountsListQuery(): InnertubeRequest = innertubeRequest(AppClient.TV) {
        accountReadMask = InnertubeAccountReadMask(returnOwner = true)
    }
}
