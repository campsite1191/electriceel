package com.campsite1191.cove.media.youtubeapi.next.v1.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

@Serializable(with = VideoOwner.JsonSerializer2::class)
class VideoOwner {
    private var mThumbnails: List<Thumbnail>? = null

    private var mVideoAuthor: String? = null

    private var mIsSubscribed: Boolean? = null

    private var mChannelId: String? = null

    private var mSubscriberCount: String? = null

    private var mSubscriberCountLong: String? = null

    private var mSubscriberCountShort: String? = null

    private var mBadgeIconTypes: List<String>? = null

    private var mBadgeStyles: List<String>? = null

    fun getVideoAuthor(): String? = mVideoAuthor

    fun isSubscribed(): Boolean? = mIsSubscribed

    fun getChannelId(): String? = mChannelId

    fun getSubscriberCount(): String? = mSubscriberCount

    fun getSubscriberCountLong(): String? = mSubscriberCountLong

    fun getSubscriberCountShort(): String? = mSubscriberCountShort

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    /**
     * The channel has YouTube's verified badge (the check after its name): its owner badge is the check icon, or says it
     * is the verified one (the icon alone isn't translated, the style may be missing).
     */
    fun isVerified(): Boolean {
        if (mBadgeIconTypes != null && mBadgeIconTypes!!.contains(BADGE_ICON_VERIFIED)) {
            return true
        }

        return mBadgeStyles != null && mBadgeStyles!!.contains(BADGE_STYLE_VERIFIED)
    }

    companion object {
        const val BADGE_ICON_VERIFIED = "CHECK_CIRCLE_THICK"
        const val BADGE_STYLE_VERIFIED = "BADGE_STYLE_TYPE_VERIFIED"
    }

    @Serializable
    internal data class JsonWire(
            val thumbnail: JsonWireThumbnail? = null,
            val title: JsonWireTitle? = null,
            val subscriptionButton: JsonWireSubscriptionButton? = null,
            val subscribed: Boolean? = null,
            val subscribeButton: JsonWireSubscribeButton? = null,
            val navigationEndpoint: JsonWireNavigationEndpoint? = null,
            val subscriberCountText: JsonWireSubscriberCountText2? = null,
            val longSubscriberCountText: JsonWireLongSubscriberCountText2? = null,
            val shortSubscriberCountText: JsonWireShortSubscriberCountText2? = null,
            val badges: List<JsonWireBadgesItem?>? = null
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
        internal data class JsonWireSubscriptionButton(
                val subscribed: Boolean? = null
        )

        @Serializable
        internal data class JsonWireRunsItem2(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireSubscriberCountText(
                val runs: List<JsonWireRunsItem2?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem3(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireLongSubscriberCountText(
                val runs: List<JsonWireRunsItem3?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem4(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireShortSubscriberCountText(
                val runs: List<JsonWireRunsItem4?>? = null
        )

        @Serializable
        internal data class JsonWireSubscribeButtonRenderer(
                val subscribed: Boolean? = null,
                val channelId: String? = null,
                val subscriberCountText: JsonWireSubscriberCountText? = null,
                val longSubscriberCountText: JsonWireLongSubscriberCountText? = null,
                val shortSubscriberCountText: JsonWireShortSubscriberCountText? = null
        )

        @Serializable
        internal data class JsonWireSubscribeButton(
                val subscribeButtonRenderer: JsonWireSubscribeButtonRenderer? = null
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
        internal data class JsonWireRunsItem5(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireSubscriberCountText2(
                val simpleText: String? = null,
                val runs: List<JsonWireRunsItem5?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem6(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireLongSubscriberCountText2(
                val runs: List<JsonWireRunsItem6?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem7(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireShortSubscriberCountText2(
                val runs: List<JsonWireRunsItem7?>? = null
        )

        @Serializable
        internal data class JsonWireIcon(
                val iconType: String? = null
        )

        @Serializable
        internal data class JsonWireMetadataBadgeRenderer(
                val icon: JsonWireIcon? = null,
                val style: String? = null
        )

        @Serializable
        internal data class JsonWireBadgesItem(
                val metadataBadgeRenderer: JsonWireMetadataBadgeRenderer? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<VideoOwner> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): VideoOwner =
            VideoOwner().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: VideoOwner) {
            error("VideoOwner is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value1?.let { mThumbnails = it }
        val value2 = listOf(wire).mapNotNull { it?.title }.mapNotNull { it?.simpleText }.firstOrNull()
        val value3 = listOf(wire).mapNotNull { it?.title }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value4 = value2 ?: value3
        value4?.let { mVideoAuthor = it }
        val value5 = listOf(wire).mapNotNull { it?.subscriptionButton }.mapNotNull { it?.subscribed }.firstOrNull()
        val value6 = listOf(wire).mapNotNull { it?.subscribed }.firstOrNull()
        val value7 = listOf(wire).mapNotNull { it?.subscribeButton }.mapNotNull { it?.subscribeButtonRenderer }.mapNotNull { it?.subscribed }.firstOrNull()
        val value8 = value5 ?: value6
        val value9 = value8 ?: value7
        value9?.let { mIsSubscribed = it }
        val value10 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        val value11 = listOf(wire).mapNotNull { it?.subscribeButton }.mapNotNull { it?.subscribeButtonRenderer }.mapNotNull { it?.channelId }.firstOrNull()
        val value12 = value10 ?: value11
        value12?.let { mChannelId = it }
        val value13 = listOf(wire).mapNotNull { it?.subscriberCountText }.mapNotNull { it?.simpleText }.firstOrNull()
        val value14 = listOf(wire).mapNotNull { it?.subscriberCountText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value15 = listOf(wire).mapNotNull { it?.subscribeButton }.mapNotNull { it?.subscribeButtonRenderer }.mapNotNull { it?.subscriberCountText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value16 = value13 ?: value14
        val value17 = value16 ?: value15
        value17?.let { mSubscriberCount = it }
        val value18 = listOf(wire).mapNotNull { it?.longSubscriberCountText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value19 = listOf(wire).mapNotNull { it?.subscribeButton }.mapNotNull { it?.subscribeButtonRenderer }.mapNotNull { it?.longSubscriberCountText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value20 = value18 ?: value19
        value20?.let { mSubscriberCountLong = it }
        val value21 = listOf(wire).mapNotNull { it?.shortSubscriberCountText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value22 = listOf(wire).mapNotNull { it?.subscribeButton }.mapNotNull { it?.subscribeButtonRenderer }.mapNotNull { it?.shortSubscriberCountText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value23 = value21 ?: value22
        value23?.let { mSubscriberCountShort = it }
        val value24 = listOf(wire).mapNotNull { it?.badges }.flatMap { it ?: emptyList() }.mapNotNull { it?.metadataBadgeRenderer }.mapNotNull { it?.icon }.mapNotNull { it?.iconType }.takeIf { it.isNotEmpty() }
        val value25 = value24?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value25?.let { mBadgeIconTypes = it }
        val value26 = listOf(wire).mapNotNull { it?.badges }.flatMap { it ?: emptyList() }.mapNotNull { it?.metadataBadgeRenderer }.mapNotNull { it?.style }.takeIf { it.isNotEmpty() }
        val value27 = value26?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value27?.let { mBadgeStyles = it }
    }
}
