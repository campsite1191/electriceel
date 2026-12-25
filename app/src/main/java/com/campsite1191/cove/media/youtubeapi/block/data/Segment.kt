package com.campsite1191.cove.media.youtubeapi.block.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = Segment.JsonSerializer2::class)
class Segment {
    private var categoryValue: String? = null

    private var actionTypeValue: String? = null

    private var start: Float = 0f

    private var end: Float = 0f

    private var uuid: String? = null

    val categoryProp: String? get() = categoryValue

    val startValue: Float get() = start

    val endValue: Float get() = end

    val uuidValue: String? get() = uuid

    val actionTypeProp: String? get() = actionTypeValue

    @Serializable
    internal data class JsonWire(
        val category: String? = null,
        val actionType: String? = null,
        val segment: List<Float?>? = null,
        val UUID: String? = null
    )

    internal object JsonSerializer2 : KSerializer<Segment> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): Segment = Segment().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: Segment) {
            error("Segment is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.category }.firstOrNull()
        value0?.let { categoryValue = it }
        val value1 = listOf(wire).mapNotNull { it?.actionType }.firstOrNull()
        value1?.let { actionTypeValue = it }
        val value2 = listOf(wire).mapNotNull { it?.segment }.mapNotNull { it?.getOrNull(0) }.firstOrNull()
        value2?.let { start = it }
        val value3 = listOf(wire).mapNotNull { it?.segment }.mapNotNull { it?.getOrNull(1) }.firstOrNull()
        value3?.let { end = it }
        val value4 = listOf(wire).mapNotNull { it?.UUID }.firstOrNull()
        value4?.let { uuid = it }
    }
}
