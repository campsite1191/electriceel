package com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


@Serializable(with = SectionTab.JsonSerializer2::class)
class SectionTab {
    private var title: String? = null

    private var browseId: String? = null

    /**
     * Sections == Rows in web app version
     */
    private var mSections: List<Section>? = null

    private var mNextPageKey: String? = null

    private var mReloadPageKey: String? = null

    fun getTitle(): String? = title

    fun getBrowseId(): String? = browseId

    fun getSections(): List<Section>? = mSections

    fun getNextPageKey(): String? = mNextPageKey

    fun getReloadPageKey(): String? = mReloadPageKey

    fun isEmpty(): Boolean = mSections == null

    @Serializable
    internal data class JsonWire(
            val title: String? = null,
            val endpoint: JsonWireEndpoint? = null,
            val content: JsonWireContent? = null
    ) {

        @Serializable
        internal data class JsonWireBrowseEndpoint(
                val browseId: String? = null
        )

        @Serializable
        internal data class JsonWireEndpoint(
                val browseEndpoint: JsonWireBrowseEndpoint? = null
        )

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
                val sectionListRenderer: JsonWireSectionListRenderer? = null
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
    }

    internal object JsonSerializer2 : KSerializer<SectionTab> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): SectionTab =
            SectionTab().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: SectionTab) {
            error("SectionTab is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.title }.firstOrNull()
        value0?.let { title = it }
        val value1 = listOf(wire).mapNotNull { it?.endpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        value1?.let { browseId = it }
        val value2 = listOf(wire).mapNotNull { it?.content }.mapNotNull { it?.tvSurfaceContentRenderer }.mapNotNull { it?.content }.mapNotNull { it?.sectionListRenderer }.mapNotNull { it?.contents }.flatMap { it ?: emptyList() }.mapNotNull { it?.shelfRenderer }.takeIf { it.isNotEmpty() }
        val value3 = value2?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value3?.let { mSections = it }
        val value4 = listOf(wire).mapNotNull { it?.content }.mapNotNull { it?.tvSurfaceContentRenderer }.mapNotNull { it?.content }.mapNotNull { it?.sectionListRenderer }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        value4?.let { mNextPageKey = it }
        val value5 = listOf(wire).mapNotNull { it?.content }.mapNotNull { it?.tvSurfaceContentRenderer }.mapNotNull { it?.continuation }.mapNotNull { it?.reloadContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        value5?.let { mReloadPageKey = it }
    }
}
