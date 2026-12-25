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
    private var videoIdValue: String? = null

    private var playlistIdValue: String? = null

    private var playlistIndexValue: Int = -1

    private var clickTrackingParamsValue: String? = null

    private var thumbnailsValue: List<Thumbnail>? = null

    private var channelThumbnailValue: String? = null

    private var titleValue: TextItem? = null

    private var userNameValue: TextItem? = null

    private var channelIdValue: String? = null

    private var menuChannelId: List<String>? = null

    private var feedbackTokenValue: List<String>? = null

    private var canonicalChannelUrlValue: String? = null

    private var publishedTime: String? = null

    private var viewCountTextValue: TextItem? = null

    private var shortViewCountTextValue: TextItem? = null

    private var lengthTextValue: TextItem? = null

    private var lengthTextLongValue: String? = null

    private var badgeTextValue: TextItem? = null

    private var descBadgeTextValue: String? = null

    private var badgesValue: List<MetadataBadge>? = null

    // Sometimes live video contains percent watched as first item
    private var badgeStyleValue: String? = null

    private var trackingParamsValue: String? = null

    private var percentWatchedValue: Int = -1

    private var startTimeSecondsValue: Int = 0

    private var upcomingEventTextValue: TextItem? = null

    private var upcomingEventStartTimeValue: String? = null

    private var richThumbnailUrlValue: String? = null

    val videoIdProp: String? get() = videoIdValue

    val playlistIndex: Int get() = playlistIndexValue

    val playlistIdProp: String? get() = playlistIdValue

    val thumbnailsProp: List<Thumbnail>? get() = thumbnailsValue

    val channelThumbnailProp: String? get() = channelThumbnailValue

    val titleProp: String? get() = titleValue?.let { Helpers.toString(it.textValue) }

    val userName: CharSequence? get() = userNameValue?.textValue

    val channelIdProp: String? get() = channelIdValue ?: menuChannelId?.get(0)

    val canonicalChannelUrl: String? get() = canonicalChannelUrlValue

    val publishedDate: String? get() = publishedTime

    val viewCountTextProp: CharSequence? get() = viewCountTextValue?.textValue

    val shortViewCountTextProp: CharSequence? get() = shortViewCountTextValue?.textValue

    val lengthTextProp: String? get() = lengthTextValue?.let { Helpers.toString(it.textValue) }

    val lengthTextLong: String? get() = lengthTextLongValue

    val badgeStyle: String? get() = badgeStyleValue

    fun isLive(): Boolean = BADGE_STYLE_LIVE == badgeStyleValue

    fun isUpcoming(): Boolean = BADGE_STYLE_UPCOMING == badgeStyleValue

    fun isMovie(): Boolean = BADGE_STYLE_MOVIE == badgeStyleValue

    val percentWatched: Int get() = percentWatchedValue

    val startTimeSecondsProp: Int get() = startTimeSecondsValue

    val trackingParamsProp: String? get() = trackingParamsValue

    val badgeText: String? get() = badgeTextValue?.let { Helpers.toString(it.textValue) }

    // Mostly it's a 4K label

    /**
     * Not the members' badge: the card has its own label for it (see #getMembersLabel)
     */
    val descBadgeText: String? get() {
        val membersLabel = membersLabelValue

        return if (membersLabel != null && membersLabel == descBadgeTextValue) null else descBadgeTextValue
    }

    /**
     * See MediaItem#getMembersLabel
     */
    val membersLabelValue: String? get() = MetadataBadge.findMembersLabel(badgesValue)

    /**
     * Example: Premieres 10/8/20, 1:00 AM
     */
    val upcomingEventTextProp: CharSequence? get() = upcomingEventTextValue?.textValue

    /**
     * Event start time in unix format: 1602108000
     */
    val upcomingEventStartTime: String? get() = upcomingEventStartTimeValue

    /**
     * Animated thumbnail preview in webp format
     */
    val richThumbnailUrl: String? get() = richThumbnailUrlValue

    val feedbackTokenProp: String? get() = feedbackTokenValue?.get(0)

    val clickTrackingParamsProp: String? get() = clickTrackingParamsValue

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
        override fun deserialize(decoder: Decoder): VideoItem = VideoItem().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: VideoItem) {
            error("VideoItem is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.videoId }.firstOrNull()
        value0?.let { videoIdValue = it }
        val value1 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.playlistId }.firstOrNull()
        value1?.let { playlistIdValue = it }
        val value2 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.index }.firstOrNull()
        value2?.let { playlistIndexValue = it }
        val value3 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.clickTrackingParams }.firstOrNull()
        value3?.let { clickTrackingParamsValue = it }
        val value4 = listOf(wire).mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value5 = value4?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value5?.let { thumbnailsValue = it }
        val value6 = listOf(wire).mapNotNull { it?.channelThumbnail }.mapNotNull { it?.thumbnails }.mapNotNull { it?.getOrNull(0) }.firstOrNull()
        value6?.let { channelThumbnailValue = it }
        val value7 = listOf(wire).mapNotNull { it?.title }.firstOrNull()
        value7?.let { titleValue = it }
        val value8 = listOf(wire).mapNotNull { it?.shortBylineText }.mapNotNull { it?.whole }.firstOrNull()
        val value9 = listOf(wire).mapNotNull { it?.longBylineText }.mapNotNull { it?.whole }.firstOrNull()
        val value10 = value8 ?: value9
        value10?.let { userNameValue = it }
        val value11 = listOf(wire).mapNotNull { it?.shortBylineText }.mapNotNull { it?.extra?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        val value12 = listOf(wire).mapNotNull { it?.longBylineText }.mapNotNull { it?.extra?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        val value13 = value11 ?: value12
        value13?.let { channelIdValue = it }
        val value14 = listOf(wire).mapNotNull { it?.menu }.mapNotNull { it?.menuRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.menuNavigationItemRenderer }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.takeIf { it.isNotEmpty() }
        val value15 = value14?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value15?.let { menuChannelId = it }
        val value16 = listOf(wire).mapNotNull { it?.menu }.mapNotNull { it?.menuRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.menuServiceItemRenderer }.mapNotNull { it?.serviceEndpoint }.mapNotNull { it?.feedbackEndpoint }.mapNotNull { it?.feedbackToken }.takeIf { it.isNotEmpty() }
        val value17 = value16?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value17?.let { feedbackTokenValue = it }
        val value18 = listOf(wire).mapNotNull { it?.shortBylineText }.mapNotNull { it?.extra?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.canonicalBaseUrl }.firstOrNull()
        val value19 = listOf(wire).mapNotNull { it?.longBylineText }.mapNotNull { it?.extra?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.canonicalBaseUrl }.firstOrNull()
        val value20 = value18 ?: value19
        value20?.let { canonicalChannelUrlValue = it }
        val value21 = listOf(wire).mapNotNull { it?.publishedTimeText }.mapNotNull { it?.simpleText }.firstOrNull()
        val value22 = listOf(wire).mapNotNull { it?.publishedTimeText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value23 = value21 ?: value22
        value23?.let { publishedTime = it }
        val value24 = listOf(wire).mapNotNull { it?.viewCountText }.firstOrNull()
        value24?.let { viewCountTextValue = it }
        val value25 = listOf(wire).mapNotNull { it?.shortViewCountText }.firstOrNull()
        value25?.let { shortViewCountTextValue = it }
        val value26 = listOf(wire).mapNotNull { it?.lengthText }.mapNotNull { it?.whole }.firstOrNull()
        value26?.let { lengthTextValue = it }
        val value27 = listOf(wire).mapNotNull { it?.lengthText }.mapNotNull { it?.extra?.accessibility }.mapNotNull { it?.accessibilityData }.mapNotNull { it?.label }.firstOrNull()
        value27?.let { lengthTextLongValue = it }
        val value28 = listOf(wire).mapNotNull { it?.thumbnailOverlays }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.thumbnailOverlayTimeStatusRenderer }.mapNotNull { it?.text }.firstOrNull()
        val value29 = listOf(wire).mapNotNull { it?.badges }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.liveBadge }.mapNotNull { it?.label }.firstOrNull()
        val value30 = listOf(wire).mapNotNull { it?.badges }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.upcomingEventBadge }.mapNotNull { it?.label }.firstOrNull()
        val value31 = value28 ?: value29
        val value32 = value31 ?: value30
        value32?.let { badgeTextValue = it }
        val value33 = listOf(wire).mapNotNull { it?.badges }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.metadataBadgeRenderer }.mapNotNull { it?.extra?.label }.firstOrNull()
        value33?.let { descBadgeTextValue = it }
        val value34 = listOf(wire).mapNotNull { it?.badges }.flatMap { it ?: emptyList() }.mapNotNull { it?.metadataBadgeRenderer }.mapNotNull { it?.whole }.takeIf { it.isNotEmpty() }
        val value35 = value34?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value35?.let { badgesValue = it }
        val value36 = listOf(wire).mapNotNull { it?.thumbnailOverlays }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.thumbnailOverlayTimeStatusRenderer }.mapNotNull { it?.style }.firstOrNull()
        val value37 = listOf(wire).mapNotNull { it?.thumbnailOverlays }.mapNotNull { it?.getOrNull(1) }.mapNotNull { it?.thumbnailOverlayTimeStatusRenderer }.mapNotNull { it?.style }.firstOrNull()
        val value38 = value36 ?: value37
        value38?.let { badgeStyleValue = it }
        val value39 = listOf(wire).mapNotNull { it?.trackingParams }.firstOrNull()
        value39?.let { trackingParamsValue = it }
        val value40 = listOf(wire).mapNotNull { it?.thumbnailOverlays }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.thumbnailOverlayResumePlaybackRenderer }.mapNotNull { it?.percentDurationWatched }.firstOrNull()
        value40?.let { percentWatchedValue = it }
        val value41 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.startTimeSeconds }.firstOrNull()
        value41?.let { startTimeSecondsValue = it }
        val value42 = listOf(wire).mapNotNull { it?.upcomingEventData }.mapNotNull { it?.upcomingEventText }.firstOrNull()
        value42?.let { upcomingEventTextValue = it }
        val value43 = listOf(wire).mapNotNull { it?.upcomingEventData }.mapNotNull { it?.startTime }.firstOrNull()
        value43?.let { upcomingEventStartTimeValue = it }
        val value44 = listOf(wire).mapNotNull { it?.richThumbnail }.mapNotNull { it?.movingThumbnailRenderer }.mapNotNull { it?.movingThumbnailDetails }.mapNotNull { it?.thumbnails }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.url }.firstOrNull()
        value44?.let { richThumbnailUrlValue = it }
    }
}
