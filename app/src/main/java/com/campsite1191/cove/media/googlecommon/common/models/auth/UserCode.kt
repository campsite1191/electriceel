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
    private var deviceCode: String? = null

    /**
     * Code to enter into the browser page at mVerificationUrl<br/>
     * Example: XWY-QRL-MNH
     */
    private var rawUserCode: String? = null

    private var expiresIn: Int = 0

    /**
     * In seconds to poll the server
     */
    private var pollIntervalSeconds: Int = 0

    private var verificationUrl: String? = null

    private var userCodePretty: String? = null

    val deviceCodeValue: String? get() = deviceCode

    val userCodeValue: String? get() {
        val userCode = rawUserCode ?: return null

        // Make code more readable by removing unused characters
        if (userCodePretty == null) {
            userCodePretty = userCode.replace("-", " ")
        }

        return userCodePretty
    }

    val verificationUrlValue: String? get() = verificationUrl

    val intervalValue: Int get() = pollIntervalSeconds

    val expiresInValue: Int get() = expiresIn

    @Serializable
    internal data class JsonWire(
        val device_code: String? = null,
        val user_code: String? = null,
        val expires_in: Int? = null,
        val interval: Int? = null,
        val verification_url: String? = null
    )

    internal object JsonSerializer2 : KSerializer<UserCode> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): UserCode = UserCode().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: UserCode) {
            error("UserCode is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.device_code }.firstOrNull()
        value0?.let { deviceCode = it }
        val value1 = listOf(wire).mapNotNull { it?.user_code }.firstOrNull()
        value1?.let { rawUserCode = it }
        val value2 = listOf(wire).mapNotNull { it?.expires_in }.firstOrNull()
        value2?.let { expiresIn = it }
        val value3 = listOf(wire).mapNotNull { it?.interval }.firstOrNull()
        value3?.let { pollIntervalSeconds = it }
        val value4 = listOf(wire).mapNotNull { it?.verification_url }.firstOrNull()
        value4?.let { verificationUrl = it }
    }
}
