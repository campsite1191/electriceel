package com.campsite1191.cove.media.youtubeapi.common.models.items

import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = MusicItem.JsonSerializer2::class)
class MusicItem {
    private var videoIdValue: String? = null

    private var playlistIdValue: String? = null

    private var playlistIndexValue: Int = -1

    private var thumbnailsValue: List<Thumbnail>? = null

    private var titleValue: String? = null

    private var userNameValue: String? = null

    private var viewsAndPublishedValue: String? = null

    private var viewCountTextValue: String? = null

    private var publishedTextValue: String? = null

    private var lengthTextValue: String? = null

    private var accessibilityLengthValue: String? = null

    private var channelIdValue: String? = null

    private var percentWatchedValue: Int = 0

    private var richThumbnailUrlValue: String? = null

    val videoIdProp: String? get() = videoIdValue

    val playlistIdProp: String? get() = playlistIdValue

    val playlistIndex: Int get() = playlistIndexValue

    val thumbnailsProp: List<Thumbnail>? get() = thumbnailsValue

    val titleProp: String? get() = titleValue

    val userName: String? get() = userNameValue

    val viewsAndPublishedProp: String? get() = viewsAndPublishedValue

    val viewCountTextProp: String? get() {
        if (viewCountTextValue != null) {
            return viewCountTextValue
        }

        val viewsAndPublished = viewsAndPublishedValue ?: return null

        if (!viewsAndPublished.contains(YouTubeHelper.TEXT_DELIM)) {
            return null
        }

        return viewsAndPublished.split(YouTubeHelper.TEXT_DELIM.toRegex())[0]
    }

    val publishedText: String? get() {
        if (publishedTextValue != null) {
            return publishedTextValue
        }

        val viewsAndPublished = viewsAndPublishedValue ?: return null

        if (!viewsAndPublished.contains(YouTubeHelper.TEXT_DELIM)) {
            return null
        }

        return viewsAndPublished.split(YouTubeHelper.TEXT_DELIM.toRegex())[1]
    }

    val lengthTextProp: String? get() = lengthTextValue

    val accessibilityLength: String? get() = accessibilityLengthValue

    val channelIdProp: String? get() = channelIdValue

    val percentWatched: Int get() = percentWatchedValue

    val richThumbnailUrl: String? get() = richThumbnailUrlValue

    @Serializable
    internal data class JsonWire(
        val navigationEndpoint: JsonWireNavigationEndpoint? = null,
        val thumbnail: JsonWireThumbnail? = null,
        val primaryText: JsonWirePrimaryText? = null,
        val secondaryText: JsonWireSecondaryText? = null,
        val tertiaryText: JsonWireTertiaryText? = null,
        val lengthText: JsonWireLengthText? = null,
        val menu: JsonWireMenu? = null,
        val thumbnailOverlays: List<JsonWireThumbnailOverlaysItem?>? = null,
        val richThumbnail: JsonWireRichThumbnail? = null
    ) {

        @Serializable
        internal data class JsonWireWatchEndpoint(
            val videoId: String? = null,
            val playlistId: String? = null,
            val index: Int? = null
        )

        @Serializable
        internal data class JsonWireNavigationEndpoint(
            val watchEndpoint: JsonWireWatchEndpoint? = null
        )

        @Serializable
        internal data class JsonWireThumbnail(
            val thumbnails: List<Thumbnail?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem(
            val text: String? = null
        )

        @Serializable
        internal data class JsonWirePrimaryText(
            val simpleText: String? = null,
            val runs: List<JsonWireRunsItem?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem2(
            val text: String? = null
        )

        @Serializable
        internal data class JsonWireSecondaryText(
            val simpleText: String? = null,
            val runs: List<JsonWireRunsItem2?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem3(
            val text: String? = null
        )

        @Serializable
        internal data class JsonWireTertiaryText(
            val simpleText: String? = null,
            val runs: List<JsonWireRunsItem3?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem4(
            val text: String? = null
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
        internal data class JsonWireLengthText(
            val simpleText: String? = null,
            val runs: List<JsonWireRunsItem4?>? = null,
            val accessibility: JsonWireAccessibility? = null
        )

        @Serializable
        internal data class JsonWireBrowseEndpoint(
            val browseId: String? = null
        )

        @Serializable
        internal data class JsonWireNavigationEndpoint2(
            val browseEndpoint: JsonWireBrowseEndpoint? = null
        )

        @Serializable
        internal data class JsonWireMenuNavigationItemRenderer(
            val navigationEndpoint: JsonWireNavigationEndpoint2? = null
        )

        @Serializable
        internal data class JsonWireItemsItem(
            val menuNavigationItemRenderer: JsonWireMenuNavigationItemRenderer? = null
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
        internal data class JsonWireThumbnailOverlayResumePlaybackRenderer(
            val percentDurationWatched: Int? = null
        )

        @Serializable
        internal data class JsonWireThumbnailOverlaysItem(
            val thumbnailOverlayResumePlaybackRenderer: JsonWireThumbnailOverlayResumePlaybackRenderer? = null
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

    internal object JsonSerializer2 : KSerializer<MusicItem> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): MusicItem = MusicItem().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: MusicItem) {
            error("MusicItem is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.videoId }.firstOrNull()
        value0?.let { videoIdValue = it }
        val value1 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.playlistId }.firstOrNull()
        value1?.let { playlistIdValue = it }
        val value2 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.index }.firstOrNull()
        value2?.let { playlistIndexValue = it }
        val value3 = listOf(wire).mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value4 = value3?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value4?.let { thumbnailsValue = it }
        val value5 = listOf(wire).mapNotNull { it?.primaryText }.mapNotNull { it?.simpleText }.firstOrNull()
        val value6 = listOf(wire).mapNotNull { it?.primaryText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value7 = value5 ?: value6
        value7?.let { titleValue = it }
        val value8 = listOf(wire).mapNotNull { it?.secondaryText }.mapNotNull { it?.simpleText }.firstOrNull()
        val value9 = listOf(wire).mapNotNull { it?.secondaryText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value10 = value8 ?: value9
        value10?.let { userNameValue = it }
        val value11 = listOf(wire).mapNotNull { it?.tertiaryText }.mapNotNull { it?.simpleText }.firstOrNull()
        value11?.let { viewsAndPublishedValue = it }
        val value12 = listOf(wire).mapNotNull { it?.tertiaryText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        value12?.let { viewCountTextValue = it }
        val value13 = listOf(wire).mapNotNull { it?.tertiaryText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(2) }.mapNotNull { it?.text }.firstOrNull()
        value13?.let { publishedTextValue = it }
        val value14 = listOf(wire).mapNotNull { it?.lengthText }.mapNotNull { it?.simpleText }.firstOrNull()
        val value15 = listOf(wire).mapNotNull { it?.lengthText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value16 = value14 ?: value15
        value16?.let { lengthTextValue = it }
        val value17 = listOf(wire).mapNotNull { it?.lengthText }.mapNotNull { it?.accessibility }.mapNotNull { it?.accessibilityData }.mapNotNull { it?.label }.firstOrNull()
        value17?.let { accessibilityLengthValue = it }
        val value18 = listOf(wire).mapNotNull { it?.menu }.mapNotNull { it?.menuRenderer }.mapNotNull { it?.items }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.menuNavigationItemRenderer }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        value18?.let { channelIdValue = it }
        val value19 = listOf(wire).mapNotNull { it?.thumbnailOverlays }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.thumbnailOverlayResumePlaybackRenderer }.mapNotNull { it?.percentDurationWatched }.firstOrNull()
        value19?.let { percentWatchedValue = it }
        val value20 = listOf(wire).mapNotNull { it?.richThumbnail }.mapNotNull { it?.movingThumbnailRenderer }.mapNotNull { it?.movingThumbnailDetails }.mapNotNull { it?.thumbnails }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.url }.firstOrNull()
        value20?.let { richThumbnailUrlValue = it }
    }
}
