package com.campsite1191.cove.media.youtubeapi.common.models

import com.campsite1191.cove.media.googlecommon.common.models.items.TextItem
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail
import com.campsite1191.cove.util.helpers.Helpers
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = Header.JsonSerializer2::class)
class Header {
    private var thumbnailsValue: List<Thumbnail>? = null

    private var badgeTextValue: List<TextItem>? = null

    private var percentWatchedValue: List<Int>? = null

    private var badgeStyleValue: List<String>? = null

    private var badgeIconTypeValue: List<String>? = null

    private var movingThumbnailUrlValue: String? = null

    private var titleValue: TextItem? = null

    val thumbnailsProp: List<Thumbnail>? get() = thumbnailsValue

    val badgeText: String? get() = badgeTextValue?.let { Helpers.toString(it[0].textValue) }

    val percentWatched: Int get() = percentWatchedValue?.get(0) ?: -1

    val badgeStyle: String? get() = badgeStyleValue?.get(0)

    /**
     * E.g. PLAYLISTS
     */
    val badgeIconType: String? get() = badgeIconTypeValue?.get(0)

    /**
     * Animated thumbnail preview in webp format
     */
    val movingThumbnailUrl: String? get() = movingThumbnailUrlValue

    val titleProp: String? get() = titleValue?.let { Helpers.toString(it.textValue) }

    @Serializable
    internal data class JsonWire(
        val thumbnail: JsonWireThumbnail? = null,
        val thumbnailOverlays: List<JsonWireThumbnailOverlaysItem?>? = null,
        val onFocusThumbnail: JsonWireOnFocusThumbnail? = null,
        val movingThumbnail: JsonWireMovingThumbnail? = null,
        val title: TextItem? = null
    ) {

        @Serializable
        internal data class JsonWireThumbnail(
            val thumbnails: List<Thumbnail?>? = null
        )

        @Serializable
        internal data class JsonWireIcon(
            val iconType: String? = null
        )

        @Serializable
        internal data class JsonWireThumbnailOverlayTimeStatusRenderer(
            val text: TextItem? = null,
            val style: String? = null,
            val icon: JsonWireIcon? = null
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
        internal data class JsonWireThumbnailsItem(
            val url: String? = null
        )

        @Serializable
        internal data class JsonWireOnFocusThumbnail(
            val thumbnails: List<JsonWireThumbnailsItem?>? = null
        )

        @Serializable
        internal data class JsonWireThumbnailsItem2(
            val url: String? = null
        )

        @Serializable
        internal data class JsonWireMovingThumbnail(
            val thumbnails: List<JsonWireThumbnailsItem2?>? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<Header> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): Header = Header().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: Header) {
            error("Header is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value1?.let { thumbnailsValue = it }
        val value2 = listOf(wire).mapNotNull { it?.thumbnailOverlays }.flatMap { it ?: emptyList() }.mapNotNull { it?.thumbnailOverlayTimeStatusRenderer }.mapNotNull { it?.text }.takeIf { it.isNotEmpty() }
        val value3 = value2?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value3?.let { badgeTextValue = it }
        val value4 = listOf(wire).mapNotNull { it?.thumbnailOverlays }.flatMap { it ?: emptyList() }.mapNotNull { it?.thumbnailOverlayResumePlaybackRenderer }.mapNotNull { it?.percentDurationWatched }.takeIf { it.isNotEmpty() }
        val value5 = value4?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value5?.let { percentWatchedValue = it }
        val value6 = listOf(wire).mapNotNull { it?.thumbnailOverlays }.flatMap { it ?: emptyList() }.mapNotNull { it?.thumbnailOverlayTimeStatusRenderer }.mapNotNull { it?.style }.takeIf { it.isNotEmpty() }
        val value7 = value6?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value7?.let { badgeStyleValue = it }
        val value8 = listOf(wire).mapNotNull { it?.thumbnailOverlays }.flatMap { it ?: emptyList() }.mapNotNull { it?.thumbnailOverlayTimeStatusRenderer }.mapNotNull { it?.icon }.mapNotNull { it?.iconType }.takeIf { it.isNotEmpty() }
        val value9 = value8?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value9?.let { badgeIconTypeValue = it }
        val value10 = listOf(wire).mapNotNull { it?.onFocusThumbnail }.mapNotNull { it?.thumbnails }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.url }.firstOrNull()
        val value11 = listOf(wire).mapNotNull { it?.movingThumbnail }.mapNotNull { it?.thumbnails }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.url }.firstOrNull()
        val value12 = value10 ?: value11
        value12?.let { movingThumbnailUrlValue = it }
        val value13 = listOf(wire).mapNotNull { it?.title }.firstOrNull()
        value13?.let { titleValue = it }
    }
}
