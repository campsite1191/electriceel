package com.campsite1191.cove.media.youtubeapi.block.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


@Serializable(with = Segment.JsonSerializer2::class)
class Segment {
    private var mCategory: String? = null

    private var mActionType: String? = null

    private var mStart: Float = 0f

    private var mEnd: Float = 0f

    private var mUuid: String? = null

    fun getCategory(): String? = mCategory

    fun getStart(): Float = mStart

    fun getEnd(): Float = mEnd

    fun getUuid(): String? = mUuid

    fun getActionType(): String? = mActionType

    @Serializable
    internal data class JsonWire(
            val category: String? = null,
            val actionType: String? = null,
            val segment: List<Float?>? = null,
            val UUID: String? = null
    ) {
    }

    internal object JsonSerializer2 : KSerializer<Segment> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): Segment =
            Segment().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: Segment) {
            error("Segment is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.category }.firstOrNull()
        value0?.let { mCategory = it }
        val value1 = listOf(wire).mapNotNull { it?.actionType }.firstOrNull()
        value1?.let { mActionType = it }
        val value2 = listOf(wire).mapNotNull { it?.segment }.mapNotNull { it?.getOrNull(0) }.firstOrNull()
        value2?.let { mStart = it }
        val value3 = listOf(wire).mapNotNull { it?.segment }.mapNotNull { it?.getOrNull(1) }.firstOrNull()
        value3?.let { mEnd = it }
        val value4 = listOf(wire).mapNotNull { it?.UUID }.firstOrNull()
        value4?.let { mUuid = it }
    }
}
