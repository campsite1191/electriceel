package com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

@Serializable(with = Chip.JsonSerializer2::class)
class Chip {
    private var mTitle: String? = null

    private var mReloadPageKey: String? = null

    private var mNextPageKey: String? = null

    // Next section presents only inside suggestions
    private var mItemWrappers: List<ItemWrapper>? = null

    fun getTitle(): String? = mTitle

    fun getReloadPageKey(): String? = mReloadPageKey

    fun getNextPageKey(): String? = mNextPageKey

    fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers

    @Serializable
    internal data class JsonWire(
            val text: JsonWireText? = null,
            val content: JsonWireContent? = null
    ) {

        @Serializable
        internal data class JsonWireText(
                val simpleText: String? = null
        )

        @Serializable
        internal data class JsonWireReloadContinuationData(
                val continuation: String? = null
        )

        @Serializable
        internal data class JsonWireNextContinuationData(
                val continuation: String? = null
        )

        @Serializable
        internal data class JsonWireContinuationsItem(
                val reloadContinuationData: JsonWireReloadContinuationData? = null,
                val nextContinuationData: JsonWireNextContinuationData? = null
        )

        @Serializable
        internal data class JsonWireHorizontalListRenderer(
                val continuations: List<JsonWireContinuationsItem?>? = null,
                val items: List<ItemWrapper?>? = null
        )

        @Serializable
        internal data class JsonWireContent(
                val horizontalListRenderer: JsonWireHorizontalListRenderer? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<Chip> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): Chip =
            Chip().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: Chip) {
            error("Chip is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.text }.mapNotNull { it?.simpleText }.firstOrNull()
        value0?.let { mTitle = it }
        val value1 = listOf(wire).mapNotNull { it?.content }.mapNotNull { it?.horizontalListRenderer }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.reloadContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        value1?.let { mReloadPageKey = it }
        val value2 = listOf(wire).mapNotNull { it?.content }.mapNotNull { it?.horizontalListRenderer }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        value2?.let { mNextPageKey = it }
        val value3 = listOf(wire).mapNotNull { it?.content }.mapNotNull { it?.horizontalListRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value4 = value3?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value4?.let { mItemWrappers = it }
    }
}
