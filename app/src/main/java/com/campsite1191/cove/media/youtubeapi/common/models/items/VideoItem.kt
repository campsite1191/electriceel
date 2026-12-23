package com.campsite1191.cove.media.youtubeapi.common.models.items

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.googlecommon.common.models.items.TextItem
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail
import com.campsite1191.cove.media.youtubeapi.common.models.MetadataBadge
import com.campsite1191.cove.util.helpers.Helpers
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonElement

/**
 * Root element: gridVideoRenderer/pivotVideoRenderer
 */
@Serializable(with = VideoItem.JsonSerializer2::class)
class VideoItem {
    private var mVideoId: String? = null

    private var mPlaylistId: String? = null

    private var mPlaylistIndex: Int = -1

    private var mClickTrackingParams: String? = null

    private var mThumbnails: List<Thumbnail>? = null

    private var mChannelThumbnail: String? = null

    private var mTitle: TextItem? = null

    private var mUserName: TextItem? = null

    private var mChannelId: String? = null

    private var mMenuChannelId: List<String>? = null

    private var mFeedbackToken: List<String>? = null

    private var mCanonicalChannelUrl: String? = null

    private var mPublishedTime: String? = null

    private var mViewCountText: TextItem? = null

    private var mShortViewCountText: TextItem? = null

    private var mLengthText: TextItem? = null

    private var mLengthTextLong: String? = null

    private var mBadgeText: TextItem? = null

    private var mDescBadgeText: String? = null

    private var mBadges: List<MetadataBadge>? = null

    // Sometimes live video contains percent watched as first item
    private var mBadgeStyle: String? = null

    private var mTrackingParams: String? = null

    private var mPercentWatched: Int = -1

    private var mStartTimeSeconds: Int = 0

    private var mUpcomingEventText: TextItem? = null

    private var mUpcomingEventStartTime: String? = null

    private var mRichThumbnailUrl: String? = null

    fun getVideoId(): String? = mVideoId

    fun getPlaylistIndex(): Int = mPlaylistIndex

    fun getPlaylistId(): String? = mPlaylistId

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun getChannelThumbnail(): String? = mChannelThumbnail

    fun getTitle(): String? = mTitle?.let { Helpers.toString(it.getText()) }

    fun getUserName(): CharSequence? = mUserName?.getText()

    fun getChannelId(): String? = mChannelId ?: mMenuChannelId?.get(0)

    fun getCanonicalChannelUrl(): String? = mCanonicalChannelUrl

    fun getPublishedDate(): String? = mPublishedTime

    fun getViewCountText(): CharSequence? = mViewCountText?.getText()

    fun getShortViewCountText(): CharSequence? = mShortViewCountText?.getText()

    fun getLengthText(): String? = mLengthText?.let { Helpers.toString(it.getText()) }

    fun getLengthTextLong(): String? = mLengthTextLong

    fun getBadgeStyle(): String? = mBadgeStyle

    fun isLive(): Boolean = BADGE_STYLE_LIVE == mBadgeStyle

    fun isUpcoming(): Boolean = BADGE_STYLE_UPCOMING == mBadgeStyle

    fun isMovie(): Boolean = BADGE_STYLE_MOVIE == mBadgeStyle

    fun getPercentWatched(): Int = mPercentWatched

    fun getStartTimeSeconds(): Int = mStartTimeSeconds

    fun getTrackingParams(): String? = mTrackingParams

    fun getBadgeText(): String? = mBadgeText?.let { Helpers.toString(it.getText()) }

    /**
     * Mostly it's a 4K label
     */

    /**
     * Not the members' badge: the card has its own label for it (see #getMembersLabel)
     */
    fun getDescBadgeText(): String? {
        val membersLabel = getMembersLabel()

        return if (membersLabel != null && membersLabel == mDescBadgeText) null else mDescBadgeText
    }

    /**
     * See MediaItem#getMembersLabel
     */
    fun getMembersLabel(): String? = MetadataBadge.findMembersLabel(mBadges)

    /**
     * Example: Premieres 10/8/20, 1:00 AM
     */
    fun getUpcomingEventText(): CharSequence? = mUpcomingEventText?.getText()

    /**
     * Event start time in unix format: 1602108000
     */
    fun getUpcomingEventStartTime(): String? = mUpcomingEventStartTime

    /**
     * Animated thumbnail preview in webp format
     */
    fun getRichThumbnailUrl(): String? = mRichThumbnailUrl

    fun getFeedbackToken(): String? = mFeedbackToken?.get(0)

    fun getClickTrackingParams(): String? = mClickTrackingParams

    companion object {
        private const val BADGE_STYLE_LIVE = "LIVE"
        private const val BADGE_STYLE_UPCOMING = "UPCOMING"
        private const val BADGE_STYLE_DEFAULT = "DEFAULT"
        private const val BADGE_STYLE_MOVIE = "BADGE_STYLE_TYPE_YPC"
    }

    @Serializable
    internal data class JsonWire(
            val videoId: String? = null,
            val navigationEndpoint: JsonWireNavigationEndpoint? = null,
            val thumbnail: JsonWireThumbnail? = null,
            val channelThumbnail: JsonWireChannelThumbnail? = null,
            val title: TextItem? = null,
            val shortBylineText: JsonWireShortBylineText? = null,
            val longBylineText: JsonWireLongBylineText? = null,
            val menu: JsonWireMenu? = null,
            val publishedTimeText: JsonWirePublishedTimeText? = null,
            val viewCountText: TextItem? = null,
            val shortViewCountText: TextItem? = null,
            val lengthText: JsonWireLengthText? = null,
            val thumbnailOverlays: List<JsonWireThumbnailOverlaysItem?>? = null,
            val badges: List<JsonWireBadgesItem?>? = null,
            val trackingParams: String? = null,
            val upcomingEventData: JsonWireUpcomingEventData? = null,
            val richThumbnail: JsonWireRichThumbnail? = null
    ) {

        @Serializable
        internal data class JsonWireWatchEndpoint(
                val playlistId: String? = null,
                val index: Int? = null,
                val startTimeSeconds: Int? = null
        )

        @Serializable
        internal data class JsonWireNavigationEndpoint(
                val watchEndpoint: JsonWireWatchEndpoint? = null,
                val clickTrackingParams: String? = null
        )

        @Serializable
        internal data class JsonWireThumbnail(
                val thumbnails: List<Thumbnail?>? = null
        )

        @Serializable
        internal data class JsonWireChannelThumbnail(
                val thumbnails: List<String?>? = null
        )

        @Serializable
        internal data class JsonWireBrowseEndpoint(
                val browseId: String? = null,
                val canonicalBaseUrl: String? = null
        )

        @Serializable
        internal data class JsonWireNavigationEndpoint2(
                val browseEndpoint: JsonWireBrowseEndpoint? = null
        )

        @Serializable
        internal data class JsonWireRunsItem(
                val navigationEndpoint: JsonWireNavigationEndpoint2? = null
        )

        @Serializable
        internal data class JsonWireShortBylineTextExtra(
                val runs: List<JsonWireRunsItem?>? = null
        )

        @Serializable(with = JsonWireShortBylineText.NestedSerializer::class)
        internal data class JsonWireShortBylineText(
            val whole: TextItem? = null,
            val extra: JsonWireShortBylineTextExtra? = null
        ) {
            internal object NestedSerializer : KSerializer<JsonWireShortBylineText> {
                override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor
                override fun deserialize(decoder: Decoder): JsonWireShortBylineText {
                    val element = decoder.decodeSerializableValue(JsonElement.serializer())
                    return JsonWireShortBylineText(
                        whole = APP_JSON.decodeFromJsonElement(TextItem.serializer().nullable, element),
                        extra = APP_JSON.decodeFromJsonElement(JsonWireShortBylineTextExtra.serializer(), element)
                    )
                }
                override fun serialize(encoder: Encoder, value: JsonWireShortBylineText) {
                    error("JsonWireShortBylineText is decode-only")
                }
            }
        }

        @Serializable
        internal data class JsonWireBrowseEndpoint2(
                val browseId: String? = null,
                val canonicalBaseUrl: String? = null
        )

        @Serializable
        internal data class JsonWireNavigationEndpoint3(
                val browseEndpoint: JsonWireBrowseEndpoint2? = null
        )

        @Serializable
        internal data class JsonWireRunsItem2(
                val navigationEndpoint: JsonWireNavigationEndpoint3? = null
        )

        @Serializable
        internal data class JsonWireLongBylineTextExtra(
                val runs: List<JsonWireRunsItem2?>? = null
        )

        @Serializable(with = JsonWireLongBylineText.NestedSerializer::class)
        internal data class JsonWireLongBylineText(
            val whole: TextItem? = null,
            val extra: JsonWireLongBylineTextExtra? = null
        ) {
            internal object NestedSerializer : KSerializer<JsonWireLongBylineText> {
                override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor
                override fun deserialize(decoder: Decoder): JsonWireLongBylineText {
                    val element = decoder.decodeSerializableValue(JsonElement.serializer())
                    return JsonWireLongBylineText(
                        whole = APP_JSON.decodeFromJsonElement(TextItem.serializer().nullable, element),
                        extra = APP_JSON.decodeFromJsonElement(JsonWireLongBylineTextExtra.serializer(), element)
                    )
                }
                override fun serialize(encoder: Encoder, value: JsonWireLongBylineText) {
                    error("JsonWireLongBylineText is decode-only")
                }
            }
        }

        @Serializable
        internal data class JsonWireBrowseEndpoint3(
                val browseId: String? = null
        )

        @Serializable
        internal data class JsonWireNavigationEndpoint4(
                val browseEndpoint: JsonWireBrowseEndpoint3? = null
        )

        @Serializable
        internal data class JsonWireMenuNavigationItemRenderer(
                val navigationEndpoint: JsonWireNavigationEndpoint4? = null
        )

        @Serializable
        internal data class JsonWireFeedbackEndpoint(
                val feedbackToken: String? = null
        )

        @Serializable
        internal data class JsonWireServiceEndpoint(
                val feedbackEndpoint: JsonWireFeedbackEndpoint? = null
        )

        @Serializable
        internal data class JsonWireMenuServiceItemRenderer(
                val serviceEndpoint: JsonWireServiceEndpoint? = null
        )

        @Serializable
        internal data class JsonWireItemsItem(
                val menuNavigationItemRenderer: JsonWireMenuNavigationItemRenderer? = null,
                val menuServiceItemRenderer: JsonWireMenuServiceItemRenderer? = null
        )

        @Serializable
        internal data class JsonWireMenuRenderer(
                val items: List<JsonWireItemsItem?>? = null
        )

        @Serializable
        internal data class JsonWireMenu(
                val menuRenderer: JsonWireMenuRenderer? = null
        )

        @Serializable
        internal data class JsonWireRunsItem3(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWirePublishedTimeText(
                val simpleText: String? = null,
                val runs: List<JsonWireRunsItem3?>? = null
        )

        @Serializable
        internal data class JsonWireAccessibilityData(
                val label: String? = null
        )

        @Serializable
        internal data class JsonWireAccessibility(
                val accessibilityData: JsonWireAccessibilityData? = null
        )

        @Serializable
        internal data class JsonWireLengthTextExtra(
                val accessibility: JsonWireAccessibility? = null
        )

        @Serializable(with = JsonWireLengthText.NestedSerializer::class)
        internal data class JsonWireLengthText(
            val whole: TextItem? = null,
            val extra: JsonWireLengthTextExtra? = null
        ) {
            internal object NestedSerializer : KSerializer<JsonWireLengthText> {
                override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor
                override fun deserialize(decoder: Decoder): JsonWireLengthText {
                    val element = decoder.decodeSerializableValue(JsonElement.serializer())
                    return JsonWireLengthText(
                        whole = APP_JSON.decodeFromJsonElement(TextItem.serializer().nullable, element),
                        extra = APP_JSON.decodeFromJsonElement(JsonWireLengthTextExtra.serializer(), element)
                    )
                }
                override fun serialize(encoder: Encoder, value: JsonWireLengthText) {
                    error("JsonWireLengthText is decode-only")
                }
            }
        }

        @Serializable
        internal data class JsonWireThumbnailOverlayTimeStatusRenderer(
                val text: TextItem? = null,
                val style: String? = null
        )

        @Serializable
        internal data class JsonWireThumbnailOverlayResumePlaybackRenderer(
                val percentDurationWatched: Int? = null
        )

        @Serializable
        internal data class JsonWireThumbnailOverlaysItem(
                val thumbnailOverlayTimeStatusRenderer: JsonWireThumbnailOverlayTimeStatusRenderer? = null,
                val thumbnailOverlayResumePlaybackRenderer: JsonWireThumbnailOverlayResumePlaybackRenderer? = null
        )

        @Serializable
        internal data class JsonWireLiveBadge(
                val label: TextItem? = null
        )

        @Serializable
        internal data class JsonWireUpcomingEventBadge(
                val label: TextItem? = null
        )

        @Serializable
        internal data class JsonWireMetadataBadgeRendererExtra(
                val label: String? = null
        )

        @Serializable(with = JsonWireMetadataBadgeRenderer.NestedSerializer::class)
        internal data class JsonWireMetadataBadgeRenderer(
            val whole: MetadataBadge? = null,
            val extra: JsonWireMetadataBadgeRendererExtra? = null
        ) {
            internal object NestedSerializer : KSerializer<JsonWireMetadataBadgeRenderer> {
                override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor
                override fun deserialize(decoder: Decoder): JsonWireMetadataBadgeRenderer {
                    val element = decoder.decodeSerializableValue(JsonElement.serializer())
                    return JsonWireMetadataBadgeRenderer(
                        whole = APP_JSON.decodeFromJsonElement(MetadataBadge.serializer().nullable, element),
                        extra = APP_JSON.decodeFromJsonElement(JsonWireMetadataBadgeRendererExtra.serializer(), element)
                    )
                }
                override fun serialize(encoder: Encoder, value: JsonWireMetadataBadgeRenderer) {
                    error("JsonWireMetadataBadgeRenderer is decode-only")
                }
            }
        }

        @Serializable
        internal data class JsonWireBadgesItem(
                val liveBadge: JsonWireLiveBadge? = null,
                val upcomingEventBadge: JsonWireUpcomingEventBadge? = null,
                val metadataBadgeRenderer: JsonWireMetadataBadgeRenderer? = null
        )

        @Serializable
        internal data class JsonWireUpcomingEventData(
                val upcomingEventText: TextItem? = null,
                val startTime: String? = null
        )

        @Serializable
        internal data class JsonWireThumbnailsItem(
                val url: String? = null
        )

        @Serializable
        internal data class JsonWireMovingThumbnailDetails(
                val thumbnails: List<JsonWireThumbnailsItem?>? = null
        )

        @Serializable
        internal data class JsonWireMovingThumbnailRenderer(
                val movingThumbnailDetails: JsonWireMovingThumbnailDetails? = null
        )

        @Serializable
        internal data class JsonWireRichThumbnail(
                val movingThumbnailRenderer: JsonWireMovingThumbnailRenderer? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<VideoItem> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): VideoItem =
            VideoItem().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: VideoItem) {
            error("VideoItem is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.videoId }.firstOrNull()
        value0?.let { mVideoId = it }
        val value1 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.playlistId }.firstOrNull()
        value1?.let { mPlaylistId = it }
        val value2 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.index }.firstOrNull()
        value2?.let { mPlaylistIndex = it }
        val value3 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.clickTrackingParams }.firstOrNull()
        value3?.let { mClickTrackingParams = it }
        val value4 = listOf(wire).mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value5 = value4?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value5?.let { mThumbnails = it }
        val value6 = listOf(wire).mapNotNull { it?.channelThumbnail }.mapNotNull { it?.thumbnails }.mapNotNull { it?.getOrNull(0) }.firstOrNull()
        value6?.let { mChannelThumbnail = it }
        val value7 = listOf(wire).mapNotNull { it?.title }.firstOrNull()
        value7?.let { mTitle = it }
        val value8 = listOf(wire).mapNotNull { it?.shortBylineText }.mapNotNull { it?.whole }.firstOrNull()
        val value9 = listOf(wire).mapNotNull { it?.longBylineText }.mapNotNull { it?.whole }.firstOrNull()
        val value10 = value8 ?: value9
        value10?.let { mUserName = it }
        val value11 = listOf(wire).mapNotNull { it?.shortBylineText }.mapNotNull { it?.extra?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        val value12 = listOf(wire).mapNotNull { it?.longBylineText }.mapNotNull { it?.extra?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        val value13 = value11 ?: value12
        value13?.let { mChannelId = it }
        val value14 = listOf(wire).mapNotNull { it?.menu }.mapNotNull { it?.menuRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.menuNavigationItemRenderer }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.takeIf { it.isNotEmpty() }
        val value15 = value14?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value15?.let { mMenuChannelId = it }
        val value16 = listOf(wire).mapNotNull { it?.menu }.mapNotNull { it?.menuRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.menuServiceItemRenderer }.mapNotNull { it?.serviceEndpoint }.mapNotNull { it?.feedbackEndpoint }.mapNotNull { it?.feedbackToken }.takeIf { it.isNotEmpty() }
        val value17 = value16?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value17?.let { mFeedbackToken = it }
        val value18 = listOf(wire).mapNotNull { it?.shortBylineText }.mapNotNull { it?.extra?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.canonicalBaseUrl }.firstOrNull()
        val value19 = listOf(wire).mapNotNull { it?.longBylineText }.mapNotNull { it?.extra?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.canonicalBaseUrl }.firstOrNull()
        val value20 = value18 ?: value19
        value20?.let { mCanonicalChannelUrl = it }
        val value21 = listOf(wire).mapNotNull { it?.publishedTimeText }.mapNotNull { it?.simpleText }.firstOrNull()
        val value22 = listOf(wire).mapNotNull { it?.publishedTimeText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value23 = value21 ?: value22
        value23?.let { mPublishedTime = it }
        val value24 = listOf(wire).mapNotNull { it?.viewCountText }.firstOrNull()
        value24?.let { mViewCountText = it }
        val value25 = listOf(wire).mapNotNull { it?.shortViewCountText }.firstOrNull()
        value25?.let { mShortViewCountText = it }
        val value26 = listOf(wire).mapNotNull { it?.lengthText }.mapNotNull { it?.whole }.firstOrNull()
        value26?.let { mLengthText = it }
        val value27 = listOf(wire).mapNotNull { it?.lengthText }.mapNotNull { it?.extra?.accessibility }.mapNotNull { it?.accessibilityData }.mapNotNull { it?.label }.firstOrNull()
        value27?.let { mLengthTextLong = it }
        val value28 = listOf(wire).mapNotNull { it?.thumbnailOverlays }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.thumbnailOverlayTimeStatusRenderer }.mapNotNull { it?.text }.firstOrNull()
        val value29 = listOf(wire).mapNotNull { it?.badges }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.liveBadge }.mapNotNull { it?.label }.firstOrNull()
        val value30 = listOf(wire).mapNotNull { it?.badges }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.upcomingEventBadge }.mapNotNull { it?.label }.firstOrNull()
        val value31 = value28 ?: value29
        val value32 = value31 ?: value30
        value32?.let { mBadgeText = it }
        val value33 = listOf(wire).mapNotNull { it?.badges }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.metadataBadgeRenderer }.mapNotNull { it?.extra?.label }.firstOrNull()
        value33?.let { mDescBadgeText = it }
        val value34 = listOf(wire).mapNotNull { it?.badges }.flatMap { it ?: emptyList() }.mapNotNull { it?.metadataBadgeRenderer }.mapNotNull { it?.whole }.takeIf { it.isNotEmpty() }
        val value35 = value34?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value35?.let { mBadges = it }
        val value36 = listOf(wire).mapNotNull { it?.thumbnailOverlays }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.thumbnailOverlayTimeStatusRenderer }.mapNotNull { it?.style }.firstOrNull()
        val value37 = listOf(wire).mapNotNull { it?.thumbnailOverlays }.mapNotNull { it?.getOrNull(1) }.mapNotNull { it?.thumbnailOverlayTimeStatusRenderer }.mapNotNull { it?.style }.firstOrNull()
        val value38 = value36 ?: value37
        value38?.let { mBadgeStyle = it }
        val value39 = listOf(wire).mapNotNull { it?.trackingParams }.firstOrNull()
        value39?.let { mTrackingParams = it }
        val value40 = listOf(wire).mapNotNull { it?.thumbnailOverlays }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.thumbnailOverlayResumePlaybackRenderer }.mapNotNull { it?.percentDurationWatched }.firstOrNull()
        value40?.let { mPercentWatched = it }
        val value41 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.startTimeSeconds }.firstOrNull()
        value41?.let { mStartTimeSeconds = it }
        val value42 = listOf(wire).mapNotNull { it?.upcomingEventData }.mapNotNull { it?.upcomingEventText }.firstOrNull()
        value42?.let { mUpcomingEventText = it }
        val value43 = listOf(wire).mapNotNull { it?.upcomingEventData }.mapNotNull { it?.startTime }.firstOrNull()
        value43?.let { mUpcomingEventStartTime = it }
        val value44 = listOf(wire).mapNotNull { it?.richThumbnail }.mapNotNull { it?.movingThumbnailRenderer }.mapNotNull { it?.movingThumbnailDetails }.mapNotNull { it?.thumbnails }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.url }.firstOrNull()
        value44?.let { mRichThumbnailUrl = it }
    }
}
