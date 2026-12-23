package com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.v2

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.Section
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

@Serializable(with = TwoColumnSection.JsonSerializer2::class)
class TwoColumnSection : Section() {
    private var mTitle: TextItem? = null

    /**
     * New type of playlist. Example: type in search page: "Сто лучших клипов 90-х"
     */
    private var mItemWrappers: List<ItemWrapper>? = null

    private var mNextPageKey2: String? = null

    override fun getTitle(): String? {
        return Helpers.toString(mTitle!!.getText())
    }

    override fun getNextPageKey(): String? = mNextPageKey2

    override fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers

    @Serializable
    internal data class JsonWire(
            val leftColumn: JsonWireLeftColumn? = null,
            val rightColumn: JsonWireRightColumn? = null
    ) {

        @Serializable
        internal data class JsonWireEntityMetadataRenderer(
                val title: TextItem? = null
        )

        @Serializable
        internal data class JsonWireLeftColumn(
                val entityMetadataRenderer: JsonWireEntityMetadataRenderer? = null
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
        internal data class JsonWirePlaylistVideoListRenderer(
                val contents: List<ItemWrapper?>? = null,
                val continuations: List<JsonWireContinuationsItem?>? = null
        )

        @Serializable
        internal data class JsonWireRightColumn(
                val playlistVideoListRenderer: JsonWirePlaylistVideoListRenderer? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<TwoColumnSection> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): TwoColumnSection =
            TwoColumnSection().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: TwoColumnSection) {
            error("TwoColumnSection is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.leftColumn }.mapNotNull { it?.entityMetadataRenderer }.mapNotNull { it?.title }.firstOrNull()
        value0?.let { mTitle = it }
        val value1 = listOf(wire).mapNotNull { it?.rightColumn }.mapNotNull { it?.playlistVideoListRenderer }.mapNotNull { it?.contents }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value2 = value1?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value2?.let { mItemWrappers = it }
        val value3 = listOf(wire).mapNotNull { it?.rightColumn }.mapNotNull { it?.playlistVideoListRenderer }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        value3?.let { mNextPageKey2 = it }
    }
}
