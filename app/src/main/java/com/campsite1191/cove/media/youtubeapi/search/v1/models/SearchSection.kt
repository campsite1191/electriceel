package com.campsite1191.cove.media.youtubeapi.search.v1.models

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonElement

import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

@Serializable(with = SearchSection.JsonSerializer2::class)
class SearchSection {
    private var mTitle: TextItem? = null

    private var mItemWrappers: List<ItemWrapper>? = null

    private var mNextPageKey: String? = null

    fun getTitle(): String? = mTitle?.let { Helpers.toString(it.getText()) }

    fun getNextPageKey(): String? = mNextPageKey

    fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers

    @Serializable
    internal data class JsonWire(
            val shelfRenderer: JsonWireShelfRenderer? = null,
            val itemSectionRenderer: JsonWireItemSectionRenderer? = null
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
                val avatarLockup: JsonWireAvatarLockup? = null,
                val title: TextItem? = null
        )

        @Serializable
        internal data class JsonWireHeaderRenderer(
                val shelfHeaderRenderer: JsonWireShelfHeaderRenderer? = null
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
        internal data class JsonWireShelfRenderer(
                val headerRenderer: JsonWireHeaderRenderer? = null,
                val content: JsonWireContent? = null
        )

        @Serializable
        internal data class JsonWireItemSectionHeaderRenderer(
                val title: TextItem? = null
        )

        @Serializable
        internal data class JsonWireHeader(
                val itemSectionHeaderRenderer: JsonWireItemSectionHeaderRenderer? = null
        )

        @Serializable
        internal data class JsonWireShelfHeaderRenderer2(
                val title: TextItem? = null
        )

        @Serializable
        internal data class JsonWireHeaderRenderer2(
                val shelfHeaderRenderer: JsonWireShelfHeaderRenderer2? = null
        )

        @Serializable
        internal data class JsonWireHorizontalListRenderer2(
                val items: List<ItemWrapper?>? = null
        )

        @Serializable
        internal data class JsonWireContent2(
                val horizontalListRenderer: JsonWireHorizontalListRenderer2? = null
        )

        @Serializable
        internal data class JsonWireShelfRenderer2(
                val headerRenderer: JsonWireHeaderRenderer2? = null,
                val content: JsonWireContent2? = null
        )

        @Serializable
        internal data class JsonWireContentsItemExtra(
                val shelfRenderer: JsonWireShelfRenderer2? = null
        )

        @Serializable(with = JsonWireContentsItem.NestedSerializer::class)
        internal data class JsonWireContentsItem(
            val whole: ItemWrapper? = null,
            val extra: JsonWireContentsItemExtra? = null
        ) {
            internal object NestedSerializer : KSerializer<JsonWireContentsItem> {
                override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor
                override fun deserialize(decoder: Decoder): JsonWireContentsItem {
                    val element = decoder.decodeSerializableValue(JsonElement.serializer())
                    return JsonWireContentsItem(
                        whole = APP_JSON.decodeFromJsonElement(ItemWrapper.serializer().nullable, element),
                        extra = APP_JSON.decodeFromJsonElement(JsonWireContentsItemExtra.serializer(), element)
                    )
                }
                override fun serialize(encoder: Encoder, value: JsonWireContentsItem) {
                    error("JsonWireContentsItem is decode-only")
                }
            }
        }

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
                val header: JsonWireHeader? = null,
                val contents: List<JsonWireContentsItem?>? = null,
                val continuations: List<JsonWireContinuationsItem2?>? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<SearchSection> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): SearchSection =
            SearchSection().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: SearchSection) {
            error("SearchSection is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.shelfRenderer }.mapNotNull { it?.headerRenderer }.mapNotNull { it?.shelfHeaderRenderer }.mapNotNull { it?.avatarLockup }.mapNotNull { it?.avatarLockupRenderer }.mapNotNull { it?.title }.firstOrNull()
        val value1 = listOf(wire).mapNotNull { it?.shelfRenderer }.mapNotNull { it?.headerRenderer }.mapNotNull { it?.shelfHeaderRenderer }.mapNotNull { it?.title }.firstOrNull()
        val value2 = listOf(wire).mapNotNull { it?.itemSectionRenderer }.mapNotNull { it?.header }.mapNotNull { it?.itemSectionHeaderRenderer }.mapNotNull { it?.title }.firstOrNull()
        val value3 = listOf(wire).mapNotNull { it?.itemSectionRenderer }.mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.extra?.shelfRenderer }.mapNotNull { it?.headerRenderer }.mapNotNull { it?.shelfHeaderRenderer }.mapNotNull { it?.title }.firstOrNull()
        val value4 = value0 ?: value1
        val value5 = value4 ?: value2
        val value6 = value5 ?: value3
        value6?.let { mTitle = it }
        val value7 = listOf(wire).mapNotNull { it?.shelfRenderer }.mapNotNull { it?.content }.mapNotNull { it?.horizontalListRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value8 = listOf(wire).mapNotNull { it?.itemSectionRenderer }.mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.extra?.shelfRenderer }.mapNotNull { it?.content }.mapNotNull { it?.horizontalListRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value9 = listOf(wire).mapNotNull { it?.itemSectionRenderer }.mapNotNull { it?.contents }.flatMap { it ?: emptyList() }.mapNotNull { it?.whole }.takeIf { it.isNotEmpty() }
        val value10 = value7 ?: value8
        val value11 = value10 ?: value9
        val value12 = value11?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value12?.let { mItemWrappers = it }
        val value13 = listOf(wire).mapNotNull { it?.shelfRenderer }.mapNotNull { it?.content }.mapNotNull { it?.horizontalListRenderer }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        val value14 = listOf(wire).mapNotNull { it?.itemSectionRenderer }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        val value15 = value13 ?: value14
        value15?.let { mNextPageKey = it }
    }
}
