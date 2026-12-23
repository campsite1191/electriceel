package com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.v2.TwoColumnSection
import java.util.Collections

/**
 * Used as Channel content
 */
@Serializable(with = SectionList.JsonSerializer2::class)
class SectionList {
    /**
     * Sections == Rows in web app version
     */
    private var mSections: List<Section>? = null

    /**
     * New type of playlist. Example: type in search page: "Сто лучших клипов 90-х"
     */
    private var mTwoColumnSection: TwoColumnSection? = null

    private var mNextPageKey: String? = null

    private var mReloadPageKey: String? = null

    fun getSections(): List<Section>? {
        val sections = mSections
        if (sections != null) {
            return sections
        }

        val twoColumnSection = mTwoColumnSection ?: return null
        return Collections.singletonList(twoColumnSection)
    }

    fun getNextPageKey(): String? = mNextPageKey

    fun getReloadPageKey(): String? = mReloadPageKey

    @Serializable
    internal data class JsonWire(
            val contents: JsonWireContents? = null
    ) {

        @Serializable
        internal data class JsonWireContentsItem(
                val shelfRenderer: Section? = null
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
        internal data class JsonWireSectionListRenderer(
                val contents: List<JsonWireContentsItem?>? = null,
                val continuations: List<JsonWireContinuationsItem?>? = null
        )

        @Serializable
        internal data class JsonWireContent2(
                val sectionListRenderer: JsonWireSectionListRenderer? = null,
                val twoColumnRenderer: TwoColumnSection? = null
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
        internal data class JsonWireTvBrowseRenderer(
                val content: JsonWireContent? = null
        )

        @Serializable
        internal data class JsonWireContents(
                val tvBrowseRenderer: JsonWireTvBrowseRenderer? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<SectionList> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): SectionList =
            SectionList().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: SectionList) {
            error("SectionList is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.tvBrowseRenderer }.mapNotNull { it?.content }.mapNotNull { it?.tvSurfaceContentRenderer }.mapNotNull { it?.content }.mapNotNull { it?.sectionListRenderer }.mapNotNull { it?.contents }.flatMap { it ?: emptyList() }.mapNotNull { it?.shelfRenderer }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value1?.let { mSections = it }
        val value2 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.tvBrowseRenderer }.mapNotNull { it?.content }.mapNotNull { it?.tvSurfaceContentRenderer }.mapNotNull { it?.content }.mapNotNull { it?.twoColumnRenderer }.firstOrNull()
        value2?.let { mTwoColumnSection = it }
        val value3 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.tvBrowseRenderer }.mapNotNull { it?.content }.mapNotNull { it?.tvSurfaceContentRenderer }.mapNotNull { it?.content }.mapNotNull { it?.sectionListRenderer }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        value3?.let { mNextPageKey = it }
        val value4 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.tvBrowseRenderer }.mapNotNull { it?.content }.mapNotNull { it?.tvSurfaceContentRenderer }.mapNotNull { it?.continuation }.mapNotNull { it?.reloadContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        value4?.let { mReloadPageKey = it }
    }
}
