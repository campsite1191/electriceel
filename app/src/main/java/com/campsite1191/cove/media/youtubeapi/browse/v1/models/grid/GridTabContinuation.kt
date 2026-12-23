package com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper
import java.util.Collections

/**
 * Used in many places: history, subscribed content continuation and channel updates browsing
 */
@Serializable(with = GridTabContinuation.JsonSerializer2::class)
class GridTabContinuation {
    private var mItemWrappers: List<ItemWrapper>? = null

    private var mNextPageKey: String? = null

    /**
     * Subscribed channel updates with button on top<br></br>
     * May have multiple buttons like "Play all", "Visit channel"
     */
    private var mChannelButtons: List<ChannelButton>? = null

    /**
     * Generic button when channel has no content.
     */
    private var mEmptyChannelButton: ChannelButton? = null

    /**
     * Generic wrapper if there's no continuation content
     */
    private var mVisitorData: String? = null

    fun getNextPageKey(): String? = mNextPageKey

    fun setNextPageKey(nextPageKey: String?) {
        mNextPageKey = nextPageKey
    }

    fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers

    fun setItemWrappers(itemWrappers: List<ItemWrapper>?) {
        mItemWrappers = itemWrappers
    }

    fun getChannelButtons(): List<ChannelButton>? {
        val channelButtons = mChannelButtons
        if (channelButtons != null) {
            return channelButtons
        }

        // Generic button when channel has no content
        val emptyChannelButton = mEmptyChannelButton
        if (emptyChannelButton != null) {
            return Collections.singletonList(emptyChannelButton)
        }

        return null
    }

    /**
     * Channel GridTab contains channel id and other stuff
     */
    fun getBrowseId(): String? {
        getChannelButtons()?.forEach { button ->
            button.getBrowseId()?.let { return it }
        }

        return null
    }

    /**
     * Could be used as a playlistId replacement
     */
    fun getParams(): String? {
        getChannelButtons()?.forEach { button ->
            button.getParams()?.let { return it }
        }

        return null
    }

    /**
     * Channel GridTab contains channel id and other stuff
     */
    fun getCanonicalBaseUrl(): String? {
        getChannelButtons()?.forEach { button ->
            button.getCanonicalBaseUrl()?.let { return it }
        }

        return null
    }

    fun getVisitorData(): String? = mVisitorData

    @Serializable
    internal data class JsonWire(
            val continuationContents: JsonWireContinuationContents? = null,
            val responseContext: JsonWireResponseContext? = null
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
        internal data class JsonWireGridContinuation(
                val items: List<ItemWrapper?>? = null,
                val continuations: List<JsonWireContinuationsItem?>? = null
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
        internal data class JsonWireGridRenderer(
                val items: List<ItemWrapper?>? = null,
                val continuations: List<JsonWireContinuationsItem2?>? = null
        )

        @Serializable
        internal data class JsonWireActionButton(
                val buttonRenderer: ChannelButton? = null
        )

        @Serializable
        internal data class JsonWireGenericPromoRenderer(
                val actionButton: JsonWireActionButton? = null
        )

        @Serializable
        internal data class JsonWireContent(
                val gridRenderer: JsonWireGridRenderer? = null,
                val genericPromoRenderer: JsonWireGenericPromoRenderer? = null
        )

        @Serializable
        internal data class JsonWireButtonsItem(
                val buttonRenderer: ChannelButton? = null
        )

        @Serializable
        internal data class JsonWireTvSurfaceHeaderRenderer(
                val buttons: List<JsonWireButtonsItem?>? = null
        )

        @Serializable
        internal data class JsonWireHeader(
                val tvSurfaceHeaderRenderer: JsonWireTvSurfaceHeaderRenderer? = null
        )

        @Serializable
        internal data class JsonWireTvSurfaceContentContinuation(
                val content: JsonWireContent? = null,
                val header: JsonWireHeader? = null
        )

        @Serializable
        internal data class JsonWireItemSectionRenderer(
                val contents: List<ItemWrapper?>? = null
        )

        @Serializable
        internal data class JsonWireContentsItem(
                val itemSectionRenderer: JsonWireItemSectionRenderer? = null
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
        internal data class JsonWireSectionListContinuation(
                val contents: List<JsonWireContentsItem?>? = null,
                val continuations: List<JsonWireContinuationsItem3?>? = null
        )

        @Serializable
        internal data class JsonWireContinuationContents(
                val gridContinuation: JsonWireGridContinuation? = null,
                val tvSurfaceContentContinuation: JsonWireTvSurfaceContentContinuation? = null,
                val sectionListContinuation: JsonWireSectionListContinuation? = null
        )

        @Serializable
        internal data class JsonWireResponseContext(
                val visitorData: String? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<GridTabContinuation> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): GridTabContinuation =
            GridTabContinuation().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: GridTabContinuation) {
            error("GridTabContinuation is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.gridContinuation }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value1 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.tvSurfaceContentContinuation }.mapNotNull { it?.content }.mapNotNull { it?.gridRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value2 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.sectionListContinuation }.mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.itemSectionRenderer }.mapNotNull { it?.contents }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value3 = value0 ?: value1
        val value4 = value3 ?: value2
        val value5 = value4?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value5?.let { mItemWrappers = it }
        val value6 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.gridContinuation }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        val value7 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.tvSurfaceContentContinuation }.mapNotNull { it?.content }.mapNotNull { it?.gridRenderer }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        val value8 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.sectionListContinuation }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        val value9 = value6 ?: value7
        val value10 = value9 ?: value8
        value10?.let { mNextPageKey = it }
        val value11 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.tvSurfaceContentContinuation }.mapNotNull { it?.header }.mapNotNull { it?.tvSurfaceHeaderRenderer }.mapNotNull { it?.buttons }.flatMap { it ?: emptyList() }.mapNotNull { it?.buttonRenderer }.takeIf { it.isNotEmpty() }
        val value12 = value11?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value12?.let { mChannelButtons = it }
        val value13 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.tvSurfaceContentContinuation }.mapNotNull { it?.content }.mapNotNull { it?.genericPromoRenderer }.mapNotNull { it?.actionButton }.mapNotNull { it?.buttonRenderer }.firstOrNull()
        value13?.let { mEmptyChannelButton = it }
        val value14 = listOf(wire).mapNotNull { it?.responseContext }.mapNotNull { it?.visitorData }.firstOrNull()
        value14?.let { mVisitorData = it }
    }
}
