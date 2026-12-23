package com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonElement

import java.util.ArrayList

@Serializable(with = SectionTabList.JsonSerializer2::class)
class SectionTabList {
    private var mTabs: List<SectionTab>? = null

    private var mSingleTab: SectionTab? = null

    private var mVisitorData: String? = null

    /**
     * Depending on query there may be multiple tabs ("zylonLeftNav":false)<br></br>
     * or there may be only one tab ("zylonLeftNav":true)
     */
    fun getTabs(): List<SectionTab>? {
        var tabs = mTabs
        val singleTab = mSingleTab
        if (tabs == null && singleTab != null) {
            tabs = ArrayList()
            tabs.add(singleTab)
            mTabs = tabs
        }

        return tabs
    }

    fun getVisitorData(): String? = mVisitorData

    @Serializable
    internal data class JsonWire(
            val contents: JsonWireContents? = null,
            val responseContext: JsonWireResponseContext? = null
    ) {

        @Serializable
        internal data class JsonWireTabsItem(
                val tabRenderer: SectionTab? = null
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
        internal data class JsonWireContent(
                val tvSecondaryNavRenderer: JsonWireTvSecondaryNavRenderer? = null
        )

        @Serializable
        internal data class JsonWireTvBrowseRendererExtra(
                val content: JsonWireContent? = null
        )

        @Serializable(with = JsonWireTvBrowseRenderer.NestedSerializer::class)
        internal data class JsonWireTvBrowseRenderer(
            val whole: SectionTab? = null,
            val extra: JsonWireTvBrowseRendererExtra? = null
        ) {
            internal object NestedSerializer : KSerializer<JsonWireTvBrowseRenderer> {
                override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor
                override fun deserialize(decoder: Decoder): JsonWireTvBrowseRenderer {
                    val element = decoder.decodeSerializableValue(JsonElement.serializer())
                    return JsonWireTvBrowseRenderer(
                        whole = APP_JSON.decodeFromJsonElement(SectionTab.serializer().nullable, element),
                        extra = APP_JSON.decodeFromJsonElement(JsonWireTvBrowseRendererExtra.serializer(), element)
                    )
                }
                override fun serialize(encoder: Encoder, value: JsonWireTvBrowseRenderer) {
                    error("JsonWireTvBrowseRenderer is decode-only")
                }
            }
        }

        @Serializable
        internal data class JsonWireContents(
                val tvBrowseRenderer: JsonWireTvBrowseRenderer? = null
        )

        @Serializable
        internal data class JsonWireResponseContext(
                val visitorData: String? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<SectionTabList> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): SectionTabList =
            SectionTabList().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: SectionTabList) {
            error("SectionTabList is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.tvBrowseRenderer }.mapNotNull { it?.extra?.content }.mapNotNull { it?.tvSecondaryNavRenderer }.mapNotNull { it?.sections }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.tvSecondaryNavSectionRenderer }.mapNotNull { it?.tabs }.flatMap { it ?: emptyList() }.mapNotNull { it?.tabRenderer }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value1?.let { mTabs = it }
        val value2 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.tvBrowseRenderer }.mapNotNull { it?.whole }.firstOrNull()
        value2?.let { mSingleTab = it }
        val value3 = listOf(wire).mapNotNull { it?.responseContext }.mapNotNull { it?.visitorData }.firstOrNull()
        value3?.let { mVisitorData = it }
    }
}
