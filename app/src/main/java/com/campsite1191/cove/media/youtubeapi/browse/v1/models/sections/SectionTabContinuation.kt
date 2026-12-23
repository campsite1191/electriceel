package com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


@Serializable(with = SectionTabContinuation.JsonSerializer2::class)
class SectionTabContinuation {
    /**
     * Sections == Rows in web app version
     */
    private var mSections: List<Section>? = null

    private var mNextPageKey: String? = null

    fun getSections(): List<Section>? = mSections

    fun getNextPageKey(): String? = mNextPageKey

    @Serializable
    internal data class JsonWire(
            val continuationContents: JsonWireContinuationContents? = null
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
        internal data class JsonWireSectionListContinuation(
                val contents: List<JsonWireContentsItem?>? = null,
                val continuations: List<JsonWireContinuationsItem?>? = null
        )

        @Serializable
        internal data class JsonWireContinuationContents(
                val sectionListContinuation: JsonWireSectionListContinuation? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<SectionTabContinuation> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): SectionTabContinuation =
            SectionTabContinuation().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: SectionTabContinuation) {
            error("SectionTabContinuation is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.sectionListContinuation }.mapNotNull { it?.contents }.flatMap { it ?: emptyList() }.mapNotNull { it?.shelfRenderer }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value1?.let { mSections = it }
        val value2 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.sectionListContinuation }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        value2?.let { mNextPageKey = it }
    }
}
