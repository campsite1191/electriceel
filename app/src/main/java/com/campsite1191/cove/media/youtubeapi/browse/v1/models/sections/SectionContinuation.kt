package com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

@Serializable(with = SectionContinuation.JsonSerializer2::class)
class SectionContinuation {
    private var mItemWrappers: List<ItemWrapper>? = null

    private var mNextPageKey: String? = null

    /**
     * Generic wrapper if there's no continuation content
     */
    private var mVisitorData: String? = null

    fun getNextPageKey(): String? = mNextPageKey

    fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers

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
        internal data class JsonWireHorizontalListContinuation(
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
        internal data class JsonWirePlaylistVideoListContinuation(
                val contents: List<ItemWrapper?>? = null,
                val continuations: List<JsonWireContinuationsItem2?>? = null
        )

        @Serializable
        internal data class JsonWireContinuationContents(
                val horizontalListContinuation: JsonWireHorizontalListContinuation? = null,
                val playlistVideoListContinuation: JsonWirePlaylistVideoListContinuation? = null
        )

        @Serializable
        internal data class JsonWireResponseContext(
                val visitorData: String? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<SectionContinuation> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): SectionContinuation =
            SectionContinuation().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: SectionContinuation) {
            error("SectionContinuation is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.horizontalListContinuation }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value1 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.playlistVideoListContinuation }.mapNotNull { it?.contents }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value2 = value0 ?: value1
        val value3 = value2?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value3?.let { mItemWrappers = it }
        val value4 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.horizontalListContinuation }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        val value5 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.playlistVideoListContinuation }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        val value6 = value4 ?: value5
        value6?.let { mNextPageKey = it }
        val value7 = listOf(wire).mapNotNull { it?.responseContext }.mapNotNull { it?.visitorData }.firstOrNull()
        value7?.let { mVisitorData = it }
    }
}
