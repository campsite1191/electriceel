package com.campsite1191.cove.media.youtubeapi.search.v1.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

@Serializable(with = SearchResult.JsonSerializer2::class)
class SearchResult {
    /**
     * Search result with multiple rows
     */
    private var mSections: List<SearchSection>? = null

    /**
     * Presents even when there is no results
     */
    private var mEstimatedResults: String? = null

    fun getNextPageKey(): String? {
        return if (mSections != null && mSections!!.isNotEmpty()) mSections!![0].getNextPageKey() else null
    }

    fun getItemWrappers(): List<ItemWrapper>? {
        return if (mSections != null && mSections!!.isNotEmpty()) mSections!![0].getItemWrappers() else null
    }

    fun getSections(): List<SearchSection>? = mSections

    fun getEstimatedResults(): String? = mEstimatedResults

    @Serializable
    internal data class JsonWire(
            val contents: JsonWireContents? = null,
            val estimatedResults: String? = null
    ) {

        @Serializable
        internal data class JsonWireSectionListRenderer(
                val contents: List<SearchSection?>? = null
        )

        @Serializable
        internal data class JsonWireContents(
                val sectionListRenderer: JsonWireSectionListRenderer? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<SearchResult> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): SearchResult =
            SearchResult().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: SearchResult) {
            error("SearchResult is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.sectionListRenderer }.mapNotNull { it?.contents }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value1?.let { mSections = it }
        val value2 = listOf(wire).mapNotNull { it?.estimatedResults }.firstOrNull()
        value2?.let { mEstimatedResults = it }
    }
}
