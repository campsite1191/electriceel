package com.campsite1191.cove.media.youtubeapi.next.v1.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

/**
 * Alt path to get like/subscribe status (when no such info in metadata section, e.g. YouTube Music items)
 */
@Serializable(with = ButtonStates.JsonSerializer2::class)
class ButtonStates {
    private var mIsSubscribeToggled: Boolean? = null

    private var mIsLikeToggled: Boolean? = null

    private var mIsDislikeToggled: Boolean? = null

    private var mChannelId: String? = null

    private var mChannelThumbnails: List<Thumbnail>? = null

    fun isSubscribeToggled(): Boolean? = mIsSubscribeToggled

    fun isLikeToggled(): Boolean? = mIsLikeToggled

    fun isDislikeToggled(): Boolean? = mIsDislikeToggled

    fun getChannelId(): String? = mChannelId

    fun getChannelThumbnails(): List<Thumbnail>? = mChannelThumbnails

    @Serializable
    internal data class JsonWire(
            val subscribeButton: JsonWireSubscribeButton? = null,
            val likeButton: JsonWireLikeButton? = null,
            val dislikeButton: JsonWireDislikeButton? = null,
            val channelButton: JsonWireChannelButton? = null
    ) {

        @Serializable
        internal data class JsonWireToggleButtonRenderer(
                val isToggled: Boolean? = null
        )

        @Serializable
        internal data class JsonWireSubscribeButton(
                val toggleButtonRenderer: JsonWireToggleButtonRenderer? = null
        )

        @Serializable
        internal data class JsonWireToggleButtonRenderer2(
                val isToggled: Boolean? = null
        )

        @Serializable
        internal data class JsonWireLikeButton(
                val toggleButtonRenderer: JsonWireToggleButtonRenderer2? = null
        )

        @Serializable
        internal data class JsonWireToggleButtonRenderer3(
                val isToggled: Boolean? = null
        )

        @Serializable
        internal data class JsonWireDislikeButton(
                val toggleButtonRenderer: JsonWireToggleButtonRenderer3? = null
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
        internal data class JsonWireThumbnail(
                val thumbnails: List<Thumbnail?>? = null
        )

        @Serializable
        internal data class JsonWireVideoOwnerRenderer(
                val navigationEndpoint: JsonWireNavigationEndpoint? = null,
                val thumbnail: JsonWireThumbnail? = null
        )

        @Serializable
        internal data class JsonWireChannelButton(
                val videoOwnerRenderer: JsonWireVideoOwnerRenderer? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<ButtonStates> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): ButtonStates =
            ButtonStates().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: ButtonStates) {
            error("ButtonStates is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.subscribeButton }.mapNotNull { it?.toggleButtonRenderer }.mapNotNull { it?.isToggled }.firstOrNull()
        value0?.let { mIsSubscribeToggled = it }
        val value1 = listOf(wire).mapNotNull { it?.likeButton }.mapNotNull { it?.toggleButtonRenderer }.mapNotNull { it?.isToggled }.firstOrNull()
        value1?.let { mIsLikeToggled = it }
        val value2 = listOf(wire).mapNotNull { it?.dislikeButton }.mapNotNull { it?.toggleButtonRenderer }.mapNotNull { it?.isToggled }.firstOrNull()
        value2?.let { mIsDislikeToggled = it }
        val value3 = listOf(wire).mapNotNull { it?.channelButton }.mapNotNull { it?.videoOwnerRenderer }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        value3?.let { mChannelId = it }
        val value4 = listOf(wire).mapNotNull { it?.channelButton }.mapNotNull { it?.videoOwnerRenderer }.mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value5 = value4?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value5?.let { mChannelThumbnails = it }
    }
}
