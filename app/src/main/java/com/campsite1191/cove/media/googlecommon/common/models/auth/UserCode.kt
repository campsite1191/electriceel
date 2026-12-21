package com.campsite1191.cove.media.googlecommon.common.models.auth

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

/**
 * Manual: https://developers.google.com/identity/protocols/oauth2/limited-input-device#success-response
 */
class UserCode {
    /**
     * Example: AH-1Ng1K8lBZcrMezwnEzpZ23VwfE8Hn7HEuNL-GbQIMYrSZhBF1j3KZ-h47-bqBB4rC6-W9xG2WHM67ZGttecz_ALOZ-JoxDQ
     */
    @JsonPath("$.device_code")
    private var mDeviceCode: String? = null

    /**
     * Code to enter into the browser page at mVerificationUrl<br/>
     * Example: XWY-QRL-MNH
     */
    @JsonPath("$.user_code")
    private var mUserCode: String? = null

    @JsonPath("$.expires_in")
    private var mExpiresIn: Int = 0

    /**
     * In seconds to poll the server
     */
    @JsonPath("$.interval")
    private var mInterval: Int = 0

    @JsonPath("$.verification_url")
    private var mVerificationUrl: String? = null

    private var mUserCodePretty: String? = null

    fun getDeviceCode(): String? = mDeviceCode

    fun getUserCode(): String? {
        val userCode = mUserCode ?: return null

        // Make code more readable by removing unused characters
        if (mUserCodePretty == null) {
            mUserCodePretty = userCode.replace("-", " ")
        }

        return mUserCodePretty
    }

    fun getVerificationUrl(): String? = mVerificationUrl

    fun getInterval(): Int = mInterval

    fun getExpiresIn(): Int = mExpiresIn
}
