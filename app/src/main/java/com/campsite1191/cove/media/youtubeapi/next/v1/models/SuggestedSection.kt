package com.campsite1191.cove.media.youtubeapi.next.v1.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.Chip
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

@Serializable(with = SuggestedSection.JsonSerializer2::class)
class SuggestedSection {
    private var mTitle: String? = null

    private var mItemWrappers: List<ItemWrapper>? = null

    private var mChips: List<Chip>? = null

    private var mNextPageKey: List<String>? = null

    fun getTitle(): String? = mTitle

    fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers

    fun getChips(): List<Chip>? = mChips

    fun getNextPageKey(): String? {
        val nextPageKey = mNextPageKey

        if (nextPageKey == null || nextPageKey.isEmpty()) {
            return null
        }

        return nextPageKey[0]
    }

    @Serializable
    internal data class JsonWire(
            val title: JsonWireTitle? = null,
            val content: JsonWireContent? = null,
            val headerRenderer: JsonWireHeaderRenderer? = null
    ) {

        @Serializable
        internal data class JsonWireRunsItem(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireTitle(
                val runs: List<JsonWireRunsItem?>? = null,
                val simpleText: String? = null
        )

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
        internal data class JsonWireChipsItem(
                val chipCloudChipRenderer: Chip? = null
        )

        @Serializable
        internal data class JsonWireChipCloudRenderer(
                val chips: List<JsonWireChipsItem?>? = null
        )

        @Serializable
        internal data class JsonWireHeaderRenderer(
                val chipCloudRenderer: JsonWireChipCloudRenderer? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<SuggestedSection> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): SuggestedSection =
            SuggestedSection().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: SuggestedSection) {
            error("SuggestedSection is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.title }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value1 = listOf(wire).mapNotNull { it?.title }.mapNotNull { it?.simpleText }.firstOrNull()
        val value2 = value0 ?: value1
        value2?.let { mTitle = it }
        val value3 = listOf(wire).mapNotNull { it?.content }.mapNotNull { it?.horizontalListRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value4 = value3?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value4?.let { mItemWrappers = it }
        val value5 = listOf(wire).mapNotNull { it?.headerRenderer }.mapNotNull { it?.chipCloudRenderer }.mapNotNull { it?.chips }.flatMap { it ?: emptyList() }.mapNotNull { it?.chipCloudChipRenderer }.takeIf { it.isNotEmpty() }
        val value6 = value5?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value6?.let { mChips = it }
        val value7 = listOf(wire).mapNotNull { it?.content }.mapNotNull { it?.horizontalListRenderer }.mapNotNull { it?.continuations }.flatMap { it ?: emptyList() }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.takeIf { it.isNotEmpty() }
        val value8 = value7?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value8?.let { mNextPageKey = it }
    }
}
