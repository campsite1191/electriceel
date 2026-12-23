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

/**
 * The answer to a hashed skipSegments request: every video whose id hash begins with the prefix
 */
@Serializable(with = HashedSegmentList.JsonSerializer::class)
class HashedSegmentList {
    private var mEntries: List<HashedSegments>? = null

    fun getEntries(): List<HashedSegments>? = mEntries

    internal object JsonSerializer : KSerializer<HashedSegmentList> {
        override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

        override fun deserialize(decoder: Decoder): HashedSegmentList {
            val element = decoder.decodeSerializableValue(JsonElement.serializer())
            val result = HashedSegmentList()
            if (element is JsonArray) {
                val list = element.mapNotNull { item ->
                    runCatching { APP_JSON.decodeFromJsonElement(HashedSegments.serializer(), item) }.getOrNull()
                }
                if (list.isNotEmpty()) result.mEntries = list
            }
            return result
        }

        override fun serialize(encoder: Encoder, value: HashedSegmentList) {
            error("HashedSegmentList is decode-only")
        }
    }
}
