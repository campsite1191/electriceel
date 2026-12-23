package com.campsite1191.cove.media.youtubeapi.next.v1.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

@Serializable(with = NextVideo.JsonSerializer2::class)
class NextVideo {
    private var mThumbnails: List<Thumbnail>? = null

    private var mTitle: String? = null

    private var mVideoId: String? = null

    private var mPlaylistId: String? = null // present only on playlists

    private var mPlaylistItemIndex: Int = -1 // index inside a playlist (present only on playlists)

    private var mAuthor: String? = null

    private var mParams: String? = null

    fun getVideoId(): String? = mVideoId

    fun getTitle(): String? = mTitle

    fun getAuthor(): String? = mAuthor

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun getPlaylistId(): String? = mPlaylistId

    fun getPlaylistItemIndex(): Int = mPlaylistItemIndex

    @Serializable
    internal data class JsonWire(
            val item: JsonWireItem? = null,
            val endpoint: JsonWireEndpoint? = null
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
        internal data class JsonWireRunsItem2(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireByline(
                val simpleText: String? = null,
                val runs: List<JsonWireRunsItem2?>? = null
        )

        @Serializable
        internal data class JsonWirePreviewButtonRenderer(
                val thumbnail: JsonWireThumbnail? = null,
                val title: JsonWireTitle? = null,
                val byline: JsonWireByline? = null
        )

        @Serializable
        internal data class JsonWireItem(
                val previewButtonRenderer: JsonWirePreviewButtonRenderer? = null
        )

        @Serializable
        internal data class JsonWireWatchEndpoint(
                val videoId: String? = null,
                val playlistId: String? = null,
                val index: Int? = null,
                val params: String? = null
        )

        @Serializable
        internal data class JsonWireEndpoint(
                val watchEndpoint: JsonWireWatchEndpoint? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<NextVideo> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): NextVideo =
            NextVideo().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: NextVideo) {
            error("NextVideo is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.item }.mapNotNull { it?.previewButtonRenderer }.mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value1 = value0?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value1?.let { mThumbnails = it }
        val value2 = listOf(wire).mapNotNull { it?.item }.mapNotNull { it?.previewButtonRenderer }.mapNotNull { it?.title }.mapNotNull { it?.simpleText }.firstOrNull()
        val value3 = listOf(wire).mapNotNull { it?.item }.mapNotNull { it?.previewButtonRenderer }.mapNotNull { it?.title }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value4 = value2 ?: value3
        value4?.let { mTitle = it }
        val value5 = listOf(wire).mapNotNull { it?.endpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.videoId }.firstOrNull()
        value5?.let { mVideoId = it }
        val value6 = listOf(wire).mapNotNull { it?.endpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.playlistId }.firstOrNull()
        value6?.let { mPlaylistId = it }
        val value7 = listOf(wire).mapNotNull { it?.endpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.index }.firstOrNull()
        value7?.let { mPlaylistItemIndex = it }
        val value8 = listOf(wire).mapNotNull { it?.item }.mapNotNull { it?.previewButtonRenderer }.mapNotNull { it?.byline }.mapNotNull { it?.simpleText }.firstOrNull()
        val value9 = listOf(wire).mapNotNull { it?.item }.mapNotNull { it?.previewButtonRenderer }.mapNotNull { it?.byline }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value10 = value8 ?: value9
        value10?.let { mAuthor = it }
        val value11 = listOf(wire).mapNotNull { it?.endpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.params }.firstOrNull()
        value11?.let { mParams = it }
    }
}
