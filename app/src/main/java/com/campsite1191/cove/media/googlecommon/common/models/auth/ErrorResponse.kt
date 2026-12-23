package com.campsite1191.cove.media.googlecommon.common.models.auth

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


@Serializable(with = ErrorResponse.JsonSerializer2::class)
open class ErrorResponse {
    protected var mError: String? = null

    protected var mErrorDescription: String? = null

    fun getError(): String? = mError

    fun getErrorDescription(): String? = mErrorDescription

    @Serializable
    internal data class JsonWire(
            val error: String? = null,
            val error_description: String? = null
    ) {
    }

    internal object JsonSerializer2 : KSerializer<ErrorResponse> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): ErrorResponse =
            ErrorResponse().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: ErrorResponse) {
            error("ErrorResponse is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.error }.firstOrNull()
        value0?.let { mError = it }
        val value1 = listOf(wire).mapNotNull { it?.error_description }.firstOrNull()
        value1?.let { mErrorDescription = it }
    }
}
