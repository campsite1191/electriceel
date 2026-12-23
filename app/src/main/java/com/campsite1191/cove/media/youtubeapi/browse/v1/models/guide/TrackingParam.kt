package com.campsite1191.cove.media.youtubeapi.browse.v1.models.guide

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


@Serializable(with = TrackingParam.JsonSerializer2::class)
class TrackingParam {
    private var mService: String? = null

    private var mParams: List<Param>? = null

    fun getService(): String? = mService

    fun getParams(): List<Param>? = mParams

@Serializable(with = Param.JsonSerializer2::class)
    class Param {
        private var mKey: String? = null

        private var mValue: String? = null

        fun getKey(): String? = mKey

        fun getValue(): String? = mValue

        companion object {
            const val KEY_E = "e"
            const val KEY_LOGGED_IN = "logged_in"
            const val KEY_SUGGESTXP = "sugexp"
            const val KEY_SUGGEST_TOKEN = "suggest_token"
        }

    @Serializable
    internal data class JsonWire(
            val key: String? = null,
            val value: String? = null
    ) {
    }

    internal object JsonSerializer2 : KSerializer<Param> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): Param =
            Param().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: Param) {
            error("Param is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.key }.firstOrNull()
        value0?.let { mKey = it }
        val value1 = listOf(wire).mapNotNull { it?.value }.firstOrNull()
        value1?.let { mValue = it }
    }
}

    companion object {
        const val SERVICE_GFEEDBACK = "GFEEDBACK"
        const val SERVICE_SUGGEST = "SUGGEST"
    }

    @Serializable
    internal data class JsonWire(
            val service: String? = null,
            val params: List<Param?>? = null
    ) {
    }

    internal object JsonSerializer2 : KSerializer<TrackingParam> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): TrackingParam =
            TrackingParam().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: TrackingParam) {
            error("TrackingParam is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.service }.firstOrNull()
        value0?.let { mService = it }
        val value1 = listOf(wire).mapNotNull { it?.params }.firstOrNull()
        val value2 = value1?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value2?.let { mParams = it }
    }
}
