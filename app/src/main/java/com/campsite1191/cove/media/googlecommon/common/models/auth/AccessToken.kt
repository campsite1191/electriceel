package com.campsite1191.cove.media.googlecommon.common.models.auth

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * https://developers.google.com/identity/protocols/oauth2/limited-input-device#access-granted
 */
@Serializable(with = AccessToken.JsonSerializer2::class)
class AccessToken : ErrorResponse() {
    private var accessToken: String? = null

    private var expiresIn: Int = 0

    private var refreshToken: String? = null

    private var scope: String? = null

    private var tokenType: String? = null

    val accessTokenValue: String? get() = accessToken

    val expiresInValue: Int get() = expiresIn

    val refreshTokenValue: String? get() = refreshToken

    val scopeValue: String? get() = scope

    val tokenTypeValue: String? get() = tokenType

    @Serializable
    internal data class JsonWire(
        val error: String? = null,
        val error_description: String? = null,
        val access_token: String? = null,
        val expires_in: Int? = null,
        val refresh_token: String? = null,
        val scope: String? = null,
        val token_type: String? = null
    )

    internal object JsonSerializer2 : KSerializer<AccessToken> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): AccessToken = AccessToken().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: AccessToken) {
            error("AccessToken is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.error }.firstOrNull()
        value0?.let { errorValue = it }
        val value1 = listOf(wire).mapNotNull { it?.error_description }.firstOrNull()
        value1?.let { errorDescriptionValue = it }
        val value2 = listOf(wire).mapNotNull { it?.access_token }.firstOrNull()
        value2?.let { accessToken = it }
        val value3 = listOf(wire).mapNotNull { it?.expires_in }.firstOrNull()
        value3?.let { expiresIn = it }
        val value4 = listOf(wire).mapNotNull { it?.refresh_token }.firstOrNull()
        value4?.let { refreshToken = it }
        val value5 = listOf(wire).mapNotNull { it?.scope }.firstOrNull()
        value5?.let { scope = it }
        val value6 = listOf(wire).mapNotNull { it?.token_type }.firstOrNull()
        value6?.let { tokenType = it }
    }
}
