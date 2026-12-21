package com.campsite1191.cove.media.googlecommon.common.models.auth

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

/**
 * https://developers.google.com/identity/protocols/oauth2/limited-input-device#access-granted
 */
class AccessToken : ErrorResponse() {
    @JsonPath("$.access_token")
    private var mAccessToken: String? = null

    @JsonPath("$.expires_in")
    private var mExpiresIn: Int = 0

    @JsonPath("$.refresh_token")
    private var mRefreshToken: String? = null

    @JsonPath("$.scope")
    private var mScope: String? = null

    @JsonPath("$.token_type")
    private var mTokenType: String? = null

    fun getAccessToken(): String? = mAccessToken

    fun getExpiresIn(): Int = mExpiresIn

    fun getRefreshToken(): String? = mRefreshToken

    fun getScope(): String? = mScope

    fun getTokenType(): String? = mTokenType
}
