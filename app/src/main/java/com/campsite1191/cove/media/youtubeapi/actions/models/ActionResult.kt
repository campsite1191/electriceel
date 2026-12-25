package com.campsite1191.cove.media.youtubeapi.actions.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = ActionResult.JsonSerializer2::class)
class ActionResult {
    /**
     * Serves as result health checking
     */
    private var trackingParams: String? = null

    /**
     * Serves as result health checking
     */
    private var visitorDataValue: String? = null

    /**
     * Serves as result health checking (playlist/create on the TV embedded client answers without the two above)
     */
    private var playlistIdValue: String? = null

    val playlistIdProp: String? get() = playlistIdValue

    @Serializable
    internal data class JsonWire(
        val responseContext: JsonWireResponseContext? = null,
        val playlistId: String? = null
    ) {

        @Serializable
        internal data class JsonWireServiceTrackingParamsItem(
            val service: String? = null
        )

        @Serializable
        internal data class JsonWireResponseContext(
            val serviceTrackingParams: List<JsonWireServiceTrackingParamsItem?>? = null,
            val visitorData: String? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<ActionResult> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): ActionResult = ActionResult().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: ActionResult) {
            error("ActionResult is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.responseContext }.mapNotNull { it?.serviceTrackingParams }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.service }.firstOrNull()
        value0?.let { trackingParams = it }
        val value1 = listOf(wire).mapNotNull { it?.responseContext }.mapNotNull { it?.visitorData }.firstOrNull()
        value1?.let { visitorDataValue = it }
        val value2 = listOf(wire).mapNotNull { it?.playlistId }.firstOrNull()
        value2?.let { playlistIdValue = it }
    }
}
