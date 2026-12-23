package com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

@Serializable(with = GridTab.JsonSerializer2::class)
class GridTab {
    private var mTitle: String? = null

    private var mTitleAlt: String? = null

    private var mThumbnails: List<Thumbnail>? = null

    private var mBrowseId: String? = null

    /**
     * Not used
     */
    private var mParams: String? = null

    private var mItemWrappers: List<ItemWrapper>? = null

    /**
     * Used in continue Tabs
     */
    private var mNextPageKey: String? = null

    /**
     * Used in query User Library: Playlist, Watch Later, My videos
     */
    private var mReloadPageKey: String? = null

    /**
     * Marks tab after that should come Playlists
     */
    private var mUnselectable: Boolean = false

    /**
     * Channel mark that there is new content available
     */
    private var mPresentationStyle: String? = null

    fun getTitle(): String? = mTitle

    fun getTitleAlt(): String? = mTitleAlt

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun getBrowseId(): String? = mBrowseId

    fun getNextPageKey(): String? = mNextPageKey

    fun getReloadPageKey(): String? = mReloadPageKey

    fun getParams(): String? = mParams

    fun isUnselectable(): Boolean = mUnselectable

    fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers

    fun hasNewContent(): Boolean = PRESENTATION_NEW_CONTENT == mPresentationStyle

    override fun equals(obj: Any?): Boolean {
        if (obj is GridTab) {
            return Helpers.equals(mTitle, obj.getTitle()) &&
                Helpers.equals(mReloadPageKey, obj.getReloadPageKey()) &&
                Helpers.equals(mNextPageKey, obj.getNextPageKey())
        }

        return false
    }

    companion object {
        private const val PRESENTATION_NEW_CONTENT = "NEW_CONTENT"
    }

    @Serializable
    internal data class JsonWire(
            val title: String? = null,
            val accessibility: JsonWireAccessibility? = null,
            val thumbnail: JsonWireThumbnail? = null,
            val endpoint: JsonWireEndpoint? = null,
            val content: JsonWireContent? = null,
            val contents: List<JsonWireContentsItem?>? = null,
            val continuations: List<JsonWireContinuationsItem2?>? = null,
            val unselectable: Boolean? = null,
            val presentationStyle: JsonWirePresentationStyle? = null
    ) {

        @Serializable
        internal data class JsonWireAccessibilityData(
                val label: String? = null
        )

        @Serializable
        internal data class JsonWireAccessibility(
                val accessibilityData: JsonWireAccessibilityData? = null
        )

        @Serializable
        internal data class JsonWireThumbnail(
                val thumbnails: List<Thumbnail?>? = null
        )

        @Serializable
        internal data class JsonWireBrowseEndpoint(
                val browseId: String? = null,
                val params: String? = null
        )

        @Serializable
        internal data class JsonWireEndpoint(
                val browseEndpoint: JsonWireBrowseEndpoint? = null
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
        internal data class JsonWireGridRenderer(
                val items: List<ItemWrapper?>? = null,
                val continuations: List<JsonWireContinuationsItem?>? = null
        )

        @Serializable
        internal data class JsonWireContent2(
                val gridRenderer: JsonWireGridRenderer? = null
        )

        @Serializable
        internal data class JsonWireReloadContinuationData(
                val continuation: String? = null
        )

        @Serializable
        internal data class JsonWireContinuation(
                val reloadContinuationData: JsonWireReloadContinuationData? = null
        )

        @Serializable
        internal data class JsonWireTvSurfaceContentRenderer(
                val content: JsonWireContent2? = null,
                val continuation: JsonWireContinuation? = null
        )

        @Serializable
        internal data class JsonWireContent(
                val tvSurfaceContentRenderer: JsonWireTvSurfaceContentRenderer? = null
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
        internal data class JsonWireNextContinuationData2(
                val continuation: String? = null
        )

        @Serializable
        internal data class JsonWireContinuationsItem2(
                val nextContinuationData: JsonWireNextContinuationData2? = null
        )

        @Serializable
        internal data class JsonWirePresentationStyle(
                val style: String? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<GridTab> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): GridTab =
            GridTab().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: GridTab) {
            error("GridTab is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.title }.firstOrNull()
        value0?.let { mTitle = it }
        val value1 = listOf(wire).mapNotNull { it?.accessibility }.mapNotNull { it?.accessibilityData }.mapNotNull { it?.label }.firstOrNull()
        value1?.let { mTitleAlt = it }
        val value2 = listOf(wire).mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value3 = value2?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value3?.let { mThumbnails = it }
        val value4 = listOf(wire).mapNotNull { it?.endpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        value4?.let { mBrowseId = it }
        val value5 = listOf(wire).mapNotNull { it?.endpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.params }.firstOrNull()
        value5?.let { mParams = it }
        val value6 = listOf(wire).mapNotNull { it?.content }.mapNotNull { it?.tvSurfaceContentRenderer }.mapNotNull { it?.content }.mapNotNull { it?.gridRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value7 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.itemSectionRenderer }.mapNotNull { it?.contents }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value8 = value6 ?: value7
        val value9 = value8?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value9?.let { mItemWrappers = it }
        val value10 = listOf(wire).mapNotNull { it?.content }.mapNotNull { it?.tvSurfaceContentRenderer }.mapNotNull { it?.content }.mapNotNull { it?.gridRenderer }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        val value11 = listOf(wire).mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        val value12 = value10 ?: value11
        value12?.let { mNextPageKey = it }
        val value13 = listOf(wire).mapNotNull { it?.content }.mapNotNull { it?.tvSurfaceContentRenderer }.mapNotNull { it?.continuation }.mapNotNull { it?.reloadContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        value13?.let { mReloadPageKey = it }
        val value14 = listOf(wire).mapNotNull { it?.unselectable }.firstOrNull()
        value14?.let { mUnselectable = it }
        val value15 = listOf(wire).mapNotNull { it?.presentationStyle }.mapNotNull { it?.style }.firstOrNull()
        value15?.let { mPresentationStyle = it }
    }
}
