package com.campsite1191.cove.media.youtubeapi.common.models.items

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

// root element: pivotPlaylistRenderer (e.g. Album)
@Serializable(with = PlaylistItem.JsonSerializer2::class)
class PlaylistItem {
    private var mThumbnails: List<Thumbnail>? = null

    private var mTitle: String? = null

    private var mDescription: String? = null

    private var mVideoId: String? = null

    private var mChannelId: String? = null

    private var mPlaylistId: String? = null

    private var mVideoCountText: String? = null

    private var mParams: String? = null

    fun getPlaylistId(): String? = mPlaylistId

    fun getTitle(): String? = mTitle

    fun getVideoId(): String? = mVideoId

    fun getVideoCountText(): String? = mVideoCountText

    fun getDescription(): String? = mDescription

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun getChannelId(): String? = mChannelId

    fun getParams(): String? = mParams

    @Serializable
    internal data class JsonWire(
            val thumbnail: JsonWireThumbnail? = null,
            val thumbnailRenderer: JsonWireThumbnailRenderer? = null,
            val title: JsonWireTitle? = null,
            val shortBylineText: JsonWireShortBylineText? = null,
            val navigationEndpoint: JsonWireNavigationEndpoint2? = null,
            val playlistId: String? = null,
            val videoCountText: JsonWireVideoCountText? = null
    ) {

        @Serializable
        internal data class JsonWireThumbnail(
                val thumbnails: List<Thumbnail?>? = null
        )

        @Serializable
        internal data class JsonWireThumbnail2(
                val thumbnails: List<Thumbnail?>? = null
        )

        @Serializable
        internal data class JsonWirePlaylistCustomThumbnailRenderer(
                val thumbnail: JsonWireThumbnail2? = null
        )

        @Serializable
        internal data class JsonWireThumbnail3(
                val thumbnails: List<Thumbnail?>? = null
        )

        @Serializable
        internal data class JsonWirePlaylistVideoThumbnailRenderer(
                val thumbnail: JsonWireThumbnail3? = null
        )

        @Serializable
        internal data class JsonWireThumbnailRenderer(
                val playlistCustomThumbnailRenderer: JsonWirePlaylistCustomThumbnailRenderer? = null,
                val playlistVideoThumbnailRenderer: JsonWirePlaylistVideoThumbnailRenderer? = null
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
        internal data class JsonWireBrowseEndpoint(
                val browseId: String? = null
        )

        @Serializable
        internal data class JsonWireNavigationEndpoint(
                val browseEndpoint: JsonWireBrowseEndpoint? = null
        )

        @Serializable
        internal data class JsonWireRunsItem2(
                val text: String? = null,
                val navigationEndpoint: JsonWireNavigationEndpoint? = null
        )

        @Serializable
        internal data class JsonWireShortBylineText(
                val runs: List<JsonWireRunsItem2?>? = null
        )

        @Serializable
        internal data class JsonWireWatchEndpoint(
                val videoId: String? = null,
                val playlistId: String? = null,
                val params: String? = null
        )

        @Serializable
        internal data class JsonWireNavigationEndpoint2(
                val watchEndpoint: JsonWireWatchEndpoint? = null
        )

        @Serializable
        internal data class JsonWireRunsItem3(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireVideoCountText(
                val runs: List<JsonWireRunsItem3?>? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<PlaylistItem> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): PlaylistItem =
            PlaylistItem().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: PlaylistItem) {
            error("PlaylistItem is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value1 = listOf(wire).mapNotNull { it?.thumbnailRenderer }.mapNotNull { it?.playlistCustomThumbnailRenderer }.mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value2 = listOf(wire).mapNotNull { it?.thumbnailRenderer }.mapNotNull { it?.playlistVideoThumbnailRenderer }.mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value3 = value0 ?: value1
        val value4 = value3 ?: value2
        val value5 = value4?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value5?.let { mThumbnails = it }
        val value6 = listOf(wire).mapNotNull { it?.title }.mapNotNull { it?.simpleText }.firstOrNull()
        val value7 = listOf(wire).mapNotNull { it?.title }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value8 = value6 ?: value7
        value8?.let { mTitle = it }
        val value9 = listOf(wire).mapNotNull { it?.shortBylineText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        value9?.let { mDescription = it }
        val value10 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.videoId }.firstOrNull()
        value10?.let { mVideoId = it }
        val value11 = listOf(wire).mapNotNull { it?.shortBylineText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        value11?.let { mChannelId = it }
        val value12 = listOf(wire).mapNotNull { it?.playlistId }.firstOrNull()
        val value13 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.playlistId }.firstOrNull()
        val value14 = value12 ?: value13
        value14?.let { mPlaylistId = it }
        val value15 = listOf(wire).mapNotNull { it?.videoCountText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        value15?.let { mVideoCountText = it }
        val value16 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.params }.firstOrNull()
        value16?.let { mParams = it }
    }
}
