package com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import java.util.Collections

@Serializable(with = GridTabList.JsonSerializer2::class)
class GridTabList {
    private var mTabs: List<GridTab>? = null

    private var mHistoryTab: GridTab? = null

    private var mVisitorData: String? = null

    fun getTabs(): List<GridTab>? {
        val tabs = mTabs
        if (tabs != null) {
            return tabs
        }

        val historyTab = mHistoryTab ?: return null
        return Collections.singletonList(historyTab)
    }

    fun getVisitorData(): String? = mVisitorData

    @Serializable
    internal data class JsonWire(
            val contents: JsonWireContents? = null,
            val responseContext: JsonWireResponseContext? = null
    ) {

        @Serializable
        internal data class JsonWireTabsItem(
                val tabRenderer: GridTab? = null
        )

        @Serializable
        internal data class JsonWireTvSecondaryNavSectionRenderer(
                val tabs: List<JsonWireTabsItem?>? = null
        )

        @Serializable
        internal data class JsonWireSectionsItem(
                val tvSecondaryNavSectionRenderer: JsonWireTvSecondaryNavSectionRenderer? = null
        )

        @Serializable
        internal data class JsonWireTvSecondaryNavRenderer(
                val sections: List<JsonWireSectionsItem?>? = null
        )

        @Serializable
        internal data class JsonWireContent2(
                val sectionListRenderer: GridTab? = null
        )

        @Serializable
        internal data class JsonWireTvSurfaceContentRenderer(
                val content: JsonWireContent2? = null
        )

        @Serializable
        internal data class JsonWireContent(
                val tvSecondaryNavRenderer: JsonWireTvSecondaryNavRenderer? = null,
                val tvSurfaceContentRenderer: JsonWireTvSurfaceContentRenderer? = null
        )

        @Serializable
        internal data class JsonWireTvBrowseRenderer(
                val content: JsonWireContent? = null
        )

        @Serializable
        internal data class JsonWireContents(
                val tvBrowseRenderer: JsonWireTvBrowseRenderer? = null
        )

        @Serializable
        internal data class JsonWireResponseContext(
                val visitorData: String? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<GridTabList> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): GridTabList =
            GridTabList().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: GridTabList) {
            error("GridTabList is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.tvBrowseRenderer }.mapNotNull { it?.content }.mapNotNull { it?.tvSecondaryNavRenderer }.mapNotNull { it?.sections }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.tvSecondaryNavSectionRenderer }.mapNotNull { it?.tabs }.flatMap { it ?: emptyList() }.mapNotNull { it?.tabRenderer }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value1?.let { mTabs = it }
        val value2 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.tvBrowseRenderer }.mapNotNull { it?.content }.mapNotNull { it?.tvSurfaceContentRenderer }.mapNotNull { it?.content }.mapNotNull { it?.sectionListRenderer }.firstOrNull()
        value2?.let { mHistoryTab = it }
        val value3 = listOf(wire).mapNotNull { it?.responseContext }.mapNotNull { it?.visitorData }.firstOrNull()
        value3?.let { mVisitorData = it }
    }
}
