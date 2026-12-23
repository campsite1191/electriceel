package com.campsite1191.cove.media.youtubeapi.common.models.items

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

// root element: pivotChannelRenderer
@Serializable(with = ChannelItem.JsonSerializer2::class)
class ChannelItem {
    private var mThumbnails: List<Thumbnail>? = null

    private var mTitle: String? = null

    private var mChannelId: String? = null

    private var mVideoCount1: String? = null

    private var mVideoCount2: String? = null

    private var mSubscriberCountText: String? = null

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun getTitle(): String? = mTitle

    fun getChannelId(): String? = mChannelId

    fun getVideoCountText(): String? = if (mVideoCount2 != null) "$mVideoCount1$mVideoCount2" else mVideoCount1

    fun getSubscriberCountText(): String? = mSubscriberCountText

    @Serializable
    internal data class JsonWire(
            val thumbnail: JsonWireThumbnail? = null,
            val title: JsonWireTitle? = null,
            val displayName: JsonWireDisplayName? = null,
            val channelId: String? = null,
            val navigationEndpoint: JsonWireNavigationEndpoint? = null,
            val videoCountText: JsonWireVideoCountText? = null,
            val subscriberCountText: JsonWireSubscriberCountText? = null
    ) {

        @Serializable
        internal data class JsonWireThumbnail(
                val thumbnails: List<Thumbnail?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireTitle(
                val simpleText: String? = null,
                val runs: List<JsonWireRunsItem?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem2(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireDisplayName(
                val runs: List<JsonWireRunsItem2?>? = null
        )

        @Serializable
        internal data class JsonWireBrowseEndpoint(
                val browseId: String? = null
        )

        @Serializable
        internal data class JsonWireNavigationEndpoint(
                val browseEndpoint: JsonWireBrowseEndpoint? = null
        )

        @Serializable
        internal data class JsonWireRunsItem3(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireVideoCountText(
                val runs: List<JsonWireRunsItem3?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem4(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireSubscriberCountText(
                val simpleText: String? = null,
                val runs: List<JsonWireRunsItem4?>? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<ChannelItem> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): ChannelItem =
            ChannelItem().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: ChannelItem) {
            error("ChannelItem is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value1?.let { mThumbnails = it }
        val value2 = listOf(wire).mapNotNull { it?.title }.mapNotNull { it?.simpleText }.firstOrNull()
        val value3 = listOf(wire).mapNotNull { it?.title }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value4 = listOf(wire).mapNotNull { it?.displayName }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value5 = value2 ?: value3
        val value6 = value5 ?: value4
        value6?.let { mTitle = it }
        val value7 = listOf(wire).mapNotNull { it?.channelId }.firstOrNull()
        val value8 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        val value9 = value7 ?: value8
        value9?.let { mChannelId = it }
        val value10 = listOf(wire).mapNotNull { it?.videoCountText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        value10?.let { mVideoCount1 = it }
        val value11 = listOf(wire).mapNotNull { it?.videoCountText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(1) }.mapNotNull { it?.text }.firstOrNull()
        value11?.let { mVideoCount2 = it }
        val value12 = listOf(wire).mapNotNull { it?.subscriberCountText }.mapNotNull { it?.simpleText }.firstOrNull()
        val value13 = listOf(wire).mapNotNull { it?.subscriberCountText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value14 = value12 ?: value13
        value14?.let { mSubscriberCountText = it }
    }
}
