package com.campsite1191.cove.media.youtubeapi.common.models

import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail
import com.campsite1191.cove.util.helpers.Helpers
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonElement

@Serializable(with = TileItem.JsonSerializer2::class)
class TileItem {
    private var styleValue: String? = null

    private var headerValue: Header? = null

    private var metadataValue: Metadata? = null

    private var videoIdValue: String? = null

    private var startTimeSecondsValue: Int = 0

    private var playlistIdValue: String? = null

    private var videoIds: List<String>? = null

    private var playlistIds: List<String>? = null

    private var playlistParamsValue: String? = null

    private var channelIdValue: String? = null

    private var ghostStateValue: String? = null

    private var contentTypeValue: String? = null

    private var feedbackTokenValue: List<String>? = null

    val headerProp: Header? get() = headerValue

    val metadataProp: Metadata? get() = metadataValue

    val videoIdProp: String? get() = videoIdValue ?: ServiceHelper.getFirst(videoIds)

    val titleProp: String? get() = metadataValue?.titleProp ?: headerValue?.titleProp

    /**
     * Not the members' badge: the card has its own label for it (see #getMembersLabel)
     */
    val descBadgeText: String? get() {
        val label = metadataValue?.badgeLabels?.get(0)
        val membersLabel = membersLabelValue

        return if (membersLabel != null && membersLabel == label) null else label
    }

    /**
     * See MediaItem#getMembersLabel
     */
    val membersLabelValue: String? get() = metadataValue?.membersLabelValue

    val userName: String? get() = metadataValue?.userName

    val publishedTime: String? get() = metadataValue?.publishedTime

    val viewCountTextProp: CharSequence? get() = metadataValue?.viewCountTextProp

    val upcomingEventTextProp: String? get() = null

    val thumbnailsProp: List<Thumbnail>? get() = headerValue?.thumbnailsProp

    val badgeText: String? get() = headerValue?.badgeText

    val percentWatched: Int get() = headerValue?.percentWatched ?: -1

    val startTimeSecondsProp: Int get() = startTimeSecondsValue

    val richThumbnailUrl: String? get() = headerValue?.movingThumbnailUrl

    val channelIdProp: String? get() = channelIdValue

    val playlistIndex: Int get() = 0

    val playlistIdProp: String? get() = playlistIdValue ?: ServiceHelper.getFirst(playlistIds)

    val playlistParams: String? get() = playlistParamsValue

    fun isLive(): Boolean = Helpers.equalsAny(BADGE_STYLE_LIVE, *badgeStyles)

    fun isUpcoming(): Boolean = Helpers.equalsAny(BADGE_STYLE_UPCOMING, *badgeStyles)

    fun isMovie(): Boolean = Helpers.equalsAny(BADGE_STYLE_MOVIE, *badgeStyles)

    fun isShorts(): Boolean = Helpers.equalsAny(BADGE_STYLE_SHORTS, *badgeStyles) || TILE_STYLE_SHORTS == styleValue

    fun isShow(): Boolean {
        // On Home a show is a video tile (its latest episode) that opens the show page
        return GHOST_STATE_SHOW_PAGE == ghostStateValue || headerValue?.badgeIconType == BADGE_ICON_SHOW
    }

    val feedbackTokenProp: String? get() = ServiceHelper.getFirst(feedbackTokenValue)

    val clickTrackingParamsProp: String? get() = null

    val contentTypeProp: String get() = contentTypeValue ?: CONTENT_TYPE_UNDEFINED

    private val badgeStyles: Array<String> get() {
        val headerBadge = headerValue?.badgeStyle
        val metadataBadge = metadataValue?.badgeStyles

        val result = mutableListOf<String>()

        if (headerBadge != null) {
            result.add(headerBadge)
        }

        if (metadataBadge != null) {
            result.addAll(metadataBadge)
        }

        return result.toTypedArray()
    }

    companion object {
        const val CONTENT_TYPE_UNDEFINED = "UNDEFINED"
        const val CONTENT_TYPE_CHANNEL = "TILE_CONTENT_TYPE_CHANNEL"
        const val CONTENT_TYPE_PLAYLIST = "TILE_CONTENT_TYPE_PLAYLIST"
        const val CONTENT_TYPE_VIDEO = "TILE_CONTENT_TYPE_VIDEO"
        private const val BADGE_STYLE_LIVE = "LIVE"
        private const val BADGE_STYLE_SHORTS = "SHORTS"
        private const val BADGE_STYLE_UPCOMING = "UPCOMING"
        private const val BADGE_STYLE_DEFAULT = "DEFAULT"
        private const val BADGE_STYLE_MOVIE = "BADGE_STYLE_TYPE_YPC"
        private const val TILE_STYLE_SHORTS = "TILE_STYLE_YTLR_SHORTS"

        // A show (podcast). Unlike its "N episodes" badge, these aren't translated.
        private const val GHOST_STATE_SHOW_PAGE = "GHOST_STATE_EPISODIC_SHOW_PAGE" // the show page it opens
        private const val BADGE_ICON_SHOW = "BROADCAST" // the icon of the episode count of some (a playlist has PLAYLISTS, a live LIVE)
    }

    @Serializable
    internal data class JsonWire(
        val style: String? = null,
        val header: JsonWireHeader? = null,
        val metadata: JsonWireMetadata? = null,
        val onSelectCommand: JsonWireOnSelectCommand? = null,
        val menu: JsonWireMenu? = null,
        val onLongPressCommand: JsonWireOnLongPressCommand? = null,
        val contentType: String? = null
    ) {

        @Serializable
        internal data class JsonWireThumbnailOverlaysItem(
            val tileMetadataRenderer: Metadata? = null
        )

        @Serializable
        internal data class JsonWireTileHeaderRendererExtra(
            val thumbnailOverlays: List<JsonWireThumbnailOverlaysItem?>? = null
        )

        @Serializable(with = JsonWireTileHeaderRenderer.NestedSerializer::class)
        internal data class JsonWireTileHeaderRenderer(
            val whole: Header? = null,
            val extra: JsonWireTileHeaderRendererExtra? = null
        ) {
            internal object NestedSerializer : KSerializer<JsonWireTileHeaderRenderer> {
                override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor
                override fun deserialize(decoder: Decoder): JsonWireTileHeaderRenderer {
                    val element = decoder.decodeSerializableValue(JsonElement.serializer())
                    return JsonWireTileHeaderRenderer(
                        whole = APP_JSON.decodeFromJsonElement(Header.serializer().nullable, element),
                        extra = APP_JSON.decodeFromJsonElement(JsonWireTileHeaderRendererExtra.serializer(), element)
                    )
                }
                override fun serialize(encoder: Encoder, value: JsonWireTileHeaderRenderer) {
                    error("JsonWireTileHeaderRenderer is decode-only")
                }
            }
        }

        @Serializable
        internal data class JsonWireHeader(
            val tileHeaderRenderer: JsonWireTileHeaderRenderer? = null,
            val trackTileHeaderRenderer: Header? = null
        )

        @Serializable
        internal data class JsonWireMetadata(
            val tileMetadataRenderer: Metadata? = null
        )

        @Serializable
        internal data class JsonWireReelWatchEndpoint(
            val videoId: String? = null
        )

        @Serializable
        internal data class JsonWireWatchEndpoint(
            val videoId: String? = null,
            val startTimeSeconds: Int? = null,
            val playlistId: String? = null
        )

        @Serializable
        internal data class JsonWireShowMenuCommand(
            val contentId: String? = null
        )

        @Serializable
        internal data class JsonWireWatchPlaylistEndpoint(
            val playlistId: String? = null
        )

        @Serializable
        internal data class JsonWirePreloadPageConfig(
            val ghostState: String? = null
        )

        @Serializable
        internal data class JsonWirePageAnimation(
            val preloadPageConfig: JsonWirePreloadPageConfig? = null
        )

        @Serializable
        internal data class JsonWireBrowseEndpoint(
            val params: String? = null,
            val browseId: String? = null,
            val pageAnimation: JsonWirePageAnimation? = null
        )

        @Serializable
        internal data class JsonWireOnSelectCommand(
            val reelWatchEndpoint: JsonWireReelWatchEndpoint? = null,
            val watchEndpoint: JsonWireWatchEndpoint? = null,
            val showMenuCommand: JsonWireShowMenuCommand? = null,
            val watchPlaylistEndpoint: JsonWireWatchPlaylistEndpoint? = null,
            val browseEndpoint: JsonWireBrowseEndpoint? = null
        )

        @Serializable
        internal data class JsonWireWatchEndpoint2(
            val videoId: String? = null,
            val playlistId: String? = null
        )

        @Serializable
        internal data class JsonWireNavigationEndpoint(
            val watchEndpoint: JsonWireWatchEndpoint2? = null
        )

        @Serializable
        internal data class JsonWireMenuNavigationItemRenderer(
            val navigationEndpoint: JsonWireNavigationEndpoint? = null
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
        internal data class JsonWireWatchEndpoint3(
            val videoId: String? = null,
            val playlistId: String? = null
        )

        @Serializable
        internal data class JsonWireNavigationEndpoint2(
            val watchEndpoint: JsonWireWatchEndpoint3? = null
        )

        @Serializable
        internal data class JsonWireMenuNavigationItemRenderer2(
            val navigationEndpoint: JsonWireNavigationEndpoint2? = null
        )

        @Serializable
        internal data class JsonWireFeedbackEndpoint2(
            val feedbackToken: String? = null
        )

        @Serializable
        internal data class JsonWireServiceEndpoint2(
            val feedbackEndpoint: JsonWireFeedbackEndpoint2? = null
        )

        @Serializable
        internal data class JsonWireMenuServiceItemRenderer2(
            val serviceEndpoint: JsonWireServiceEndpoint2? = null
        )

        @Serializable
        internal data class JsonWireItemsItem2(
            val menuNavigationItemRenderer: JsonWireMenuNavigationItemRenderer2? = null,
            val menuServiceItemRenderer: JsonWireMenuServiceItemRenderer2? = null
        )

        @Serializable
        internal data class JsonWireMenuRenderer2(
            val items: List<JsonWireItemsItem2?>? = null
        )

        @Serializable
        internal data class JsonWireMenu2(
            val menuRenderer: JsonWireMenuRenderer2? = null
        )

        @Serializable
        internal data class JsonWireShowMenuCommand2(
            val menu: JsonWireMenu2? = null
        )

        @Serializable
        internal data class JsonWireOnLongPressCommand(
            val showMenuCommand: JsonWireShowMenuCommand2? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<TileItem> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): TileItem = TileItem().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: TileItem) {
            error("TileItem is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.style }.firstOrNull()
        value0?.let { styleValue = it }
        val value1 = listOf(wire).mapNotNull { it?.header }.mapNotNull { it?.tileHeaderRenderer }.mapNotNull { it?.whole }.firstOrNull()
        val value2 = listOf(wire).mapNotNull { it?.header }.mapNotNull { it?.trackTileHeaderRenderer }.firstOrNull()
        val value3 = value1 ?: value2
        value3?.let { headerValue = it }
        val value4 = listOf(wire).mapNotNull { it?.metadata }.mapNotNull { it?.tileMetadataRenderer }.firstOrNull()
        val value5 = listOf(wire).mapNotNull { it?.header }.mapNotNull { it?.tileHeaderRenderer }.mapNotNull { it?.extra?.thumbnailOverlays }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.tileMetadataRenderer }.firstOrNull()
        val value6 = value4 ?: value5
        value6?.let { metadataValue = it }
        val value7 = listOf(wire).mapNotNull { it?.onSelectCommand }.mapNotNull { it?.reelWatchEndpoint }.mapNotNull { it?.videoId }.firstOrNull()
        val value8 = listOf(wire).mapNotNull { it?.onSelectCommand }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.videoId }.firstOrNull()
        val value9 = listOf(wire).mapNotNull { it?.onSelectCommand }.mapNotNull { it?.showMenuCommand }.mapNotNull { it?.contentId }.firstOrNull()
        val value10 = value7 ?: value8
        val value11 = value10 ?: value9
        value11?.let { videoIdValue = it }
        val value12 = listOf(wire).mapNotNull { it?.onSelectCommand }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.startTimeSeconds }.firstOrNull()
        value12?.let { startTimeSecondsValue = it }
        val value13 = listOf(wire).mapNotNull { it?.onSelectCommand }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.playlistId }.firstOrNull()
        val value14 = listOf(wire).mapNotNull { it?.onSelectCommand }.mapNotNull { it?.watchPlaylistEndpoint }.mapNotNull { it?.playlistId }.firstOrNull()
        val value15 = value13 ?: value14
        value15?.let { playlistIdValue = it }
        val value16 = listOf(wire).mapNotNull { it?.menu }.mapNotNull { it?.menuRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.menuNavigationItemRenderer }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.videoId }.takeIf { it.isNotEmpty() }
        val value17 = listOf(wire).mapNotNull { it?.onLongPressCommand }.mapNotNull { it?.showMenuCommand }.mapNotNull { it?.menu }.mapNotNull { it?.menuRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.menuNavigationItemRenderer }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.videoId }.takeIf { it.isNotEmpty() }
        val value18 = value16 ?: value17
        val value19 = value18?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value19?.let { videoIds = it }
        val value20 = listOf(wire).mapNotNull { it?.menu }.mapNotNull { it?.menuRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.menuNavigationItemRenderer }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.playlistId }.takeIf { it.isNotEmpty() }
        val value21 = listOf(wire).mapNotNull { it?.onLongPressCommand }.mapNotNull { it?.showMenuCommand }.mapNotNull { it?.menu }.mapNotNull { it?.menuRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.menuNavigationItemRenderer }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.playlistId }.takeIf { it.isNotEmpty() }
        val value22 = value20 ?: value21
        val value23 = value22?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value23?.let { playlistIds = it }
        val value24 = listOf(wire).mapNotNull { it?.onSelectCommand }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.params }.firstOrNull()
        value24?.let { playlistParamsValue = it }
        val value25 = listOf(wire).mapNotNull { it?.onSelectCommand }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        value25?.let { channelIdValue = it }
        val value26 = listOf(wire).mapNotNull { it?.onSelectCommand }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.pageAnimation }.mapNotNull { it?.preloadPageConfig }.mapNotNull { it?.ghostState }.firstOrNull()
        value26?.let { ghostStateValue = it }
        val value27 = listOf(wire).mapNotNull { it?.contentType }.firstOrNull()
        value27?.let { contentTypeValue = it }
        val value28 = listOf(wire).mapNotNull { it?.menu }.mapNotNull { it?.menuRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.menuServiceItemRenderer }.mapNotNull { it?.serviceEndpoint }.mapNotNull { it?.feedbackEndpoint }.mapNotNull { it?.feedbackToken }.takeIf { it.isNotEmpty() }
        val value29 = listOf(wire).mapNotNull { it?.onLongPressCommand }.mapNotNull { it?.showMenuCommand }.mapNotNull { it?.menu }.mapNotNull { it?.menuRenderer }.mapNotNull { it?.items }.flatMap { it ?: emptyList() }.mapNotNull { it?.menuServiceItemRenderer }.mapNotNull { it?.serviceEndpoint }.mapNotNull { it?.feedbackEndpoint }.mapNotNull { it?.feedbackToken }.takeIf { it.isNotEmpty() }
        val value30 = value28 ?: value29
        val value31 = value30?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value31?.let { feedbackTokenValue = it }
    }
}
