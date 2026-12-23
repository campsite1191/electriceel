package com.campsite1191.cove.media.youtubeapi.common.models.items

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

@Serializable(with = MusicItem.JsonSerializer2::class)
class MusicItem {
    private var mVideoId: String? = null

    private var mPlaylistId: String? = null

    private var mPlaylistIndex: Int = -1

    private var mThumbnails: List<Thumbnail>? = null

    private var mTitle: String? = null

    private var mUserName: String? = null

    private var mViewsAndPublished: String? = null

    private var mViewCountText: String? = null

    private var mPublishedText: String? = null

    private var mLengthText: String? = null

    private var mAccessibilityLength: String? = null

    private var mChannelId: String? = null

    private var mPercentWatched: Int = 0

    private var mRichThumbnailUrl: String? = null

    fun getVideoId(): String? = mVideoId

    fun getPlaylistId(): String? = mPlaylistId

    fun getPlaylistIndex(): Int = mPlaylistIndex

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun getTitle(): String? = mTitle

    fun getUserName(): String? = mUserName

    fun getViewsAndPublished(): String? = mViewsAndPublished

    fun getViewCountText(): String? {
        if (mViewCountText != null) {
            return mViewCountText
        }

        val viewsAndPublished = mViewsAndPublished ?: return null

        if (!viewsAndPublished.contains(YouTubeHelper.TEXT_DELIM)) {
            return null
        }

        return viewsAndPublished.split(YouTubeHelper.TEXT_DELIM.toRegex())[0]
    }

    fun getPublishedText(): String? {
        if (mPublishedText != null) {
            return mPublishedText
        }

        val viewsAndPublished = mViewsAndPublished ?: return null

        if (!viewsAndPublished.contains(YouTubeHelper.TEXT_DELIM)) {
            return null
        }

        return viewsAndPublished.split(YouTubeHelper.TEXT_DELIM.toRegex())[1]
    }

    fun getLengthText(): String? = mLengthText

    fun getAccessibilityLength(): String? = mAccessibilityLength

    fun getChannelId(): String? = mChannelId

    fun getPercentWatched(): Int = mPercentWatched

    fun getRichThumbnailUrl(): String? = mRichThumbnailUrl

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
        override fun deserialize(decoder: Decoder): MusicItem =
            MusicItem().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: MusicItem) {
            error("MusicItem is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.videoId }.firstOrNull()
        value0?.let { mVideoId = it }
        val value1 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.playlistId }.firstOrNull()
        value1?.let { mPlaylistId = it }
        val value2 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.index }.firstOrNull()
        value2?.let { mPlaylistIndex = it }
        val value3 = listOf(wire).mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value4 = value3?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value4?.let { mThumbnails = it }
        val value5 = listOf(wire).mapNotNull { it?.primaryText }.mapNotNull { it?.simpleText }.firstOrNull()
        val value6 = listOf(wire).mapNotNull { it?.primaryText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value7 = value5 ?: value6
        value7?.let { mTitle = it }
        val value8 = listOf(wire).mapNotNull { it?.secondaryText }.mapNotNull { it?.simpleText }.firstOrNull()
        val value9 = listOf(wire).mapNotNull { it?.secondaryText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value10 = value8 ?: value9
        value10?.let { mUserName = it }
        val value11 = listOf(wire).mapNotNull { it?.tertiaryText }.mapNotNull { it?.simpleText }.firstOrNull()
        value11?.let { mViewsAndPublished = it }
        val value12 = listOf(wire).mapNotNull { it?.tertiaryText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        value12?.let { mViewCountText = it }
        val value13 = listOf(wire).mapNotNull { it?.tertiaryText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(2) }.mapNotNull { it?.text }.firstOrNull()
        value13?.let { mPublishedText = it }
        val value14 = listOf(wire).mapNotNull { it?.lengthText }.mapNotNull { it?.simpleText }.firstOrNull()
        val value15 = listOf(wire).mapNotNull { it?.lengthText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value16 = value14 ?: value15
        value16?.let { mLengthText = it }
        val value17 = listOf(wire).mapNotNull { it?.lengthText }.mapNotNull { it?.accessibility }.mapNotNull { it?.accessibilityData }.mapNotNull { it?.label }.firstOrNull()
        value17?.let { mAccessibilityLength = it }
        val value18 = listOf(wire).mapNotNull { it?.menu }.mapNotNull { it?.menuRenderer }.mapNotNull { it?.items }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.menuNavigationItemRenderer }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        value18?.let { mChannelId = it }
        val value19 = listOf(wire).mapNotNull { it?.thumbnailOverlays }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.thumbnailOverlayResumePlaybackRenderer }.mapNotNull { it?.percentDurationWatched }.firstOrNull()
        value19?.let { mPercentWatched = it }
        val value20 = listOf(wire).mapNotNull { it?.richThumbnail }.mapNotNull { it?.movingThumbnailRenderer }.mapNotNull { it?.movingThumbnailDetails }.mapNotNull { it?.thumbnails }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.url }.firstOrNull()
        value20?.let { mRichThumbnailUrl = it }
    }
}
