package com.campsite1191.cove.media.youtubeapi.search.v1.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

@Serializable(with = SearchResultContinuation.JsonSerializer2::class)
class SearchResultContinuation {
    private var mItemWrappers: List<ItemWrapper>? = null

    private var mNextPageKey: String? = null

    /**
     * Presents even when there is no results
     */
    private var mEstimatedResults: String? = null

    fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers

    fun getNextPageKey(): String? = mNextPageKey

    fun getEstimatedResults(): String? = mEstimatedResults

    @Serializable
    internal data class JsonWire(
            val continuationContents: JsonWireContinuationContents? = null,
            val estimatedResults: String? = null
    ) {

        @Serializable
        internal data class JsonWireNextContinuationData(
                val continuation: String? = null
        )

        @Serializable
        internal data class JsonWireContinuationsItem(
                val nextContinuationData: JsonWireNextContinuationData? = null
        )

        @Serializable
        internal data class JsonWireHorizontalListRenderer(
                val items: List<ItemWrapper?>? = null,
                val continuations: List<JsonWireContinuationsItem?>? = null
        )

        @Serializable
        internal data class JsonWireContent(
                val horizontalListRenderer: JsonWireHorizontalListRenderer? = null
        )

        @Serializable
        internal data class JsonWireShelfRenderer(
                val content: JsonWireContent? = null
        )

        @Serializable
        internal data class JsonWireNextContinuationData2(
                val continuation: String? = null
        )

        @Serializable
        internal data class JsonWireContinuationsItem2(
                val nextContinuationData: JsonWireNextContinuationData2? = null
        )

        @Serializable
        internal data class JsonWireItemSectionRenderer(
                val contents: List<ItemWrapper?>? = null,
                val continuations: List<JsonWireContinuationsItem2?>? = null
        )

        @Serializable
        internal data class JsonWireContentsItem(
                val shelfRenderer: JsonWireShelfRenderer? = null,
                val itemSectionRenderer: JsonWireItemSectionRenderer? = null
        )

        @Serializable
        internal data class JsonWireSectionListContinuation(
                val contents: List<JsonWireContentsItem?>? = null
        )

        @Serializable
        internal data class JsonWireNextContinuationData3(
                val continuation: String? = null
        )

        @Serializable
        internal data class JsonWireContinuationsItem3(
                val nextContinuationData: JsonWireNextContinuationData3? = null
        )

        @Serializable
        internal data class JsonWireHorizontalListContinuation(
                val items: List<ItemWrapper?>? = null,
                val continuations: List<JsonWireContinuationsItem3?>? = null
        )

        @Serializable
        internal data class JsonWireNextContinuationData4(
                val continuation: String? = null
        )

        @Serializable
        internal data class JsonWireContinuationsItem4(
                val nextContinuationData: JsonWireNextContinuationData4? = null
        )

        @Serializable
        internal data class JsonWireItemSectionContinuation(
                val contents: List<ItemWrapper?>? = null,
                val continuations: List<JsonWireContinuationsItem4?>? = null
        )

        @Serializable
        internal data class JsonWireContinuationContents(
                val sectionListContinuation: JsonWireSectionListContinuation? = null,
                val horizontalListContinuation: JsonWireHorizontalListContinuation? = null,
                val itemSectionContinuation: JsonWireItemSectionContinuation? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<SearchResultContinuation> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): SearchResultContinuation =
            SearchResultContinuation().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: SearchResultContinuation) {
            error("SearchResultContinuation is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.sectionListContinuation }.mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.shelfRenderer }.mapNotNull { it?.content }.mapNotNull { it?.horizontalListRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value1 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.horizontalListContinuation }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value2 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.itemSectionContinuation }.mapNotNull { it?.contents }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value3 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.sectionListContinuation }.mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.itemSectionRenderer }.mapNotNull { it?.contents }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value4 = value0 ?: value1
        val value5 = value4 ?: value2
        val value6 = value5 ?: value3
        val value7 = value6?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value7?.let { mItemWrappers = it }
        val value8 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.sectionListContinuation }.mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.shelfRenderer }.mapNotNull { it?.content }.mapNotNull { it?.horizontalListRenderer }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        val value9 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.horizontalListContinuation }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        val value10 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.sectionListContinuation }.mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.itemSectionRenderer }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        val value11 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.itemSectionContinuation }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        val value12 = value8 ?: value9
        val value13 = value12 ?: value10
        val value14 = value13 ?: value11
        value14?.let { mNextPageKey = it }
        val value15 = listOf(wire).mapNotNull { it?.estimatedResults }.firstOrNull()
        value15?.let { mEstimatedResults = it }
    }
}
