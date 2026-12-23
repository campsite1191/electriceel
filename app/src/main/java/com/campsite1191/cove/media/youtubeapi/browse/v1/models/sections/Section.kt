package com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

@Serializable(with = Section.JsonSerializer2::class)
open class Section {
    private var mTitle: TextItem? = null

    private var mChips: List<Chip>? = null

    private var mItemWrappers: List<ItemWrapper>? = null

    private var mNextPageKey: String? = null

    open fun getTitle(): String? = mTitle?.let { Helpers.toString(it.getText()) }

    open fun getNextPageKey(): String? = mNextPageKey

    open fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers

    fun getChips(): List<Chip>? = mChips

    @Serializable
    internal data class JsonWire(
            val title: TextItem? = null,
            val headerRenderer: JsonWireHeaderRenderer? = null,
            val content: JsonWireContent? = null
    ) {

        @Serializable
        internal data class JsonWireAvatarLockupRenderer(
                val title: TextItem? = null
        )

        @Serializable
        internal data class JsonWireAvatarLockup(
                val avatarLockupRenderer: JsonWireAvatarLockupRenderer? = null
        )

        @Serializable
        internal data class JsonWireShelfHeaderRenderer(
                val title: TextItem? = null,
                val avatarLockup: JsonWireAvatarLockup? = null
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
                val shelfHeaderRenderer: JsonWireShelfHeaderRenderer? = null,
                val chipCloudRenderer: JsonWireChipCloudRenderer? = null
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
    }

    internal object JsonSerializer2 : KSerializer<Section> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): Section =
            Section().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: Section) {
            error("Section is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.title }.firstOrNull()
        val value1 = listOf(wire).mapNotNull { it?.headerRenderer }.mapNotNull { it?.shelfHeaderRenderer }.mapNotNull { it?.title }.firstOrNull()
        val value2 = listOf(wire).mapNotNull { it?.headerRenderer }.mapNotNull { it?.shelfHeaderRenderer }.mapNotNull { it?.avatarLockup }.mapNotNull { it?.avatarLockupRenderer }.mapNotNull { it?.title }.firstOrNull()
        val value3 = value0 ?: value1
        val value4 = value3 ?: value2
        value4?.let { mTitle = it }
        val value5 = listOf(wire).mapNotNull { it?.headerRenderer }.mapNotNull { it?.chipCloudRenderer }.mapNotNull { it?.chips }.flatMap { it ?: emptyList() }.mapNotNull { it?.chipCloudChipRenderer }.takeIf { it.isNotEmpty() }
        val value6 = value5?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value6?.let { mChips = it }
        val value7 = listOf(wire).mapNotNull { it?.content }.mapNotNull { it?.horizontalListRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value8 = value7?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value8?.let { mItemWrappers = it }
        val value9 = listOf(wire).mapNotNull { it?.content }.mapNotNull { it?.horizontalListRenderer }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        value9?.let { mNextPageKey = it }
    }
}
