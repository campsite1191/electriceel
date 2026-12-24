package com.campsite1191.cove.media.youtubeapi.block.data

import androidx.core.view.isNotEmpty
import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement

@Serializable(with = SegmentList.JsonSerializer::class)
class SegmentList {
    private var segmentsValue: List<Segment>? = null

    fun getSegments(): List<Segment>? = segmentsValue

    companion object {
        fun from(segments: List<Segment>?): SegmentList {
            val list = SegmentList()
            list.segmentsValue = segments
            return list
        }
    }

    internal object JsonSerializer : KSerializer<SegmentList> {
        override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

        override fun deserialize(decoder: Decoder): SegmentList {
            val element = decoder.decodeSerializableValue(JsonElement.serializer())
            val result = SegmentList()
            if (element is JsonArray) {
                val list = element.mapNotNull { item ->
                    runCatching { APP_JSON.decodeFromJsonElement(Segment.serializer(), item) }.getOrNull()
                }
                if (list.isNotEmpty()) result.segmentsValue = list
            }
            return result
        }

        override fun serialize(encoder: Encoder, value: SegmentList) {
            error("SegmentList is decode-only")
        }
    }
}
