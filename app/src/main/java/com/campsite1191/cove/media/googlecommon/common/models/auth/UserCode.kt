package com.campsite1191.cove.media.googlecommon.common.models.auth

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


/**
 * Manual: https://developers.google.com/identity/protocols/oauth2/limited-input-device#success-response
 */
@Serializable(with = UserCode.JsonSerializer2::class)
class UserCode {
    /**
     * Example: AH-1Ng1K8lBZcrMezwnEzpZ23VwfE8Hn7HEuNL-GbQIMYrSZhBF1j3KZ-h47-bqBB4rC6-W9xG2WHM67ZGttecz_ALOZ-JoxDQ
     */
    private var mDeviceCode: String? = null

    /**
     * Code to enter into the browser page at mVerificationUrl<br/>
     * Example: XWY-QRL-MNH
     */
    private var mUserCode: String? = null

    private var mExpiresIn: Int = 0

    /**
     * In seconds to poll the server
     */
    private var mInterval: Int = 0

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

    @Serializable
    internal data class JsonWire(
            val device_code: String? = null,
            val user_code: String? = null,
            val expires_in: Int? = null,
            val interval: Int? = null,
            val verification_url: String? = null
    ) {
    }

    internal object JsonSerializer2 : KSerializer<UserCode> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): UserCode =
            UserCode().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: UserCode) {
            error("UserCode is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.device_code }.firstOrNull()
        value0?.let { mDeviceCode = it }
        val value1 = listOf(wire).mapNotNull { it?.user_code }.firstOrNull()
        value1?.let { mUserCode = it }
        val value2 = listOf(wire).mapNotNull { it?.expires_in }.firstOrNull()
        value2?.let { mExpiresIn = it }
        val value3 = listOf(wire).mapNotNull { it?.interval }.firstOrNull()
        value3?.let { mInterval = it }
        val value4 = listOf(wire).mapNotNull { it?.verification_url }.firstOrNull()
        value4?.let { mVerificationUrl = it }
    }
}
