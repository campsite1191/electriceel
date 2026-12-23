package com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


@Serializable(with = ChannelButton.JsonSerializer2::class)
class ChannelButton {
    private var mButtonText: String? = null

    private var mBrowseId: String? = null

    private var mCanonicalBaseUrl: String? = null

    private var mVideoId: String? = null // first video

    private var mParams: String? = null // something like playlistId

    fun getButtonText(): String? = mButtonText

    fun getBrowseId(): String? = mBrowseId

    fun getCanonicalBaseUrl(): String? = mCanonicalBaseUrl

    /**
     * Could be used as a playlistId replacement
     */
    fun getParams(): String? = mParams

    /**
     * First video from the channel uploads
     */
    fun getVideoId(): String? = mVideoId

    @Serializable
    internal data class JsonWire(
            val text: JsonWireText? = null,
            val navigationEndpoint: JsonWireNavigationEndpoint? = null
    ) {

        @Serializable
        internal data class JsonWireText(
                val simpleText: String? = null
        )

        @Serializable
        internal data class JsonWireBrowseEndpoint(
                val browseId: String? = null,
                val canonicalBaseUrl: String? = null
        )

        @Serializable
        internal data class JsonWireWatchEndpoint(
                val videoId: String? = null,
                val params: String? = null
        )

        @Serializable
        internal data class JsonWireNavigationEndpoint(
                val browseEndpoint: JsonWireBrowseEndpoint? = null,
                val watchEndpoint: JsonWireWatchEndpoint? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<ChannelButton> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): ChannelButton =
            ChannelButton().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: ChannelButton) {
            error("ChannelButton is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.text }.mapNotNull { it?.simpleText }.firstOrNull()
        value0?.let { mButtonText = it }
        val value1 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        value1?.let { mBrowseId = it }
        val value2 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.canonicalBaseUrl }.firstOrNull()
        value2?.let { mCanonicalBaseUrl = it }
        val value3 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.videoId }.firstOrNull()
        value3?.let { mVideoId = it }
        val value4 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.params }.firstOrNull()
        value4?.let { mParams = it }
    }
}
