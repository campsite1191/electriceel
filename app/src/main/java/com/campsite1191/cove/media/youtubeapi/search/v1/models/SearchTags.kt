package com.campsite1191.cove.media.youtubeapi.search.v1.models

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive


@Serializable(with = SearchTags.JsonSerializer::class)
class SearchTags {
    private var mSearchQuery: String? = null

    private var mSearchTags: List<String>? = null

    fun getSearchQuery(): String? = mSearchQuery

    fun getSearchTags(): List<String>? = mSearchTags

    internal object JsonSerializer : KSerializer<SearchTags> {
        override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

        override fun deserialize(decoder: Decoder): SearchTags {
            val element = decoder.decodeSerializableValue(JsonElement.serializer())
            val result = SearchTags()
            if (element is JsonArray) {
                (element.getOrNull(0) as? JsonPrimitive)?.takeIf { it.isString }?.let { result.mSearchQuery = it.content }
                val tags = (element.getOrNull(1) as? JsonArray)?.mapNotNull { tag ->
                    ((tag as? JsonArray)?.getOrNull(0) as? JsonPrimitive)?.takeIf { it.isString }?.content
                }
                if (!tags.isNullOrEmpty()) result.mSearchTags = tags
            }
            return result
        }

        override fun serialize(encoder: Encoder, value: SearchTags) {
            error("SearchTags is decode-only")
        }
    }
}
