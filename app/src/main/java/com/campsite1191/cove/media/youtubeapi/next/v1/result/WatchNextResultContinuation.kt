package com.campsite1191.cove.media.youtubeapi.next.v1.result

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

@Serializable(with = WatchNextResultContinuation.JsonSerializer2::class)
class WatchNextResultContinuation {
    private var mItemWrappers: List<ItemWrapper>? = null

    private var mNextPageKey: String? = null

    /**
     * Marker field to avoid json parser empty result warning.<br/>
     * It appeared when we reached end of the list.<br/>
     */
    private var mTrackingParams: String? = null

    fun getNextPageKey(): String? = mNextPageKey

    fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers

    @Serializable
    internal data class JsonWire(
            val continuationContents: JsonWireContinuationContents? = null,
            val contents: JsonWireContents? = null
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
        internal data class JsonWireContinuationContents(
                val horizontalListContinuation: JsonWireHorizontalListContinuation? = null
        )

        @Serializable
        internal data class JsonWireResults2(
                val trackingParams: String? = null
        )

        @Serializable
        internal data class JsonWireResults(
                val results: JsonWireResults2? = null
        )

        @Serializable
        internal data class JsonWireSingleColumnWatchNextResults(
                val results: JsonWireResults? = null
        )

        @Serializable
        internal data class JsonWireContents(
                val singleColumnWatchNextResults: JsonWireSingleColumnWatchNextResults? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<WatchNextResultContinuation> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): WatchNextResultContinuation =
            WatchNextResultContinuation().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: WatchNextResultContinuation) {
            error("WatchNextResultContinuation is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.horizontalListContinuation }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value1?.let { mItemWrappers = it }
        val value2 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.horizontalListContinuation }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        val value3 = listOf(wire).mapNotNull { it?.continuationContents }.mapNotNull { it?.horizontalListContinuation }.mapNotNull { it?.continuations }.mapNotNull { it?.getOrNull(1) }.mapNotNull { it?.nextContinuationData }.mapNotNull { it?.continuation }.firstOrNull()
        val value4 = value2 ?: value3
        value4?.let { mNextPageKey = it }
        val value5 = listOf(wire).mapNotNull { it?.contents }.mapNotNull { it?.singleColumnWatchNextResults }.mapNotNull { it?.results }.mapNotNull { it?.results }.mapNotNull { it?.trackingParams }.firstOrNull()
        value5?.let { mTrackingParams = it }
    }
}
