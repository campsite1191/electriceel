package com.campsite1191.cove.media.youtubeapi.common.models.items

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

// root element: pivotRadioRenderer (e.g. YouTube Mix)
@Serializable(with = RadioItem.JsonSerializer2::class)
class RadioItem {
    private var mPlaylistId: String? = null

    private var mVideoId: String? = null

    private var mTitle: String? = null

    private var mSecondVideoId: String? = null

    private var mVideoCountText: String? = null

    private var mVideoCountShortText: String? = null

    private var mDescription: String? = null

    private var mThumbnailText1: String? = null

    private var mThumbnailText2: String? = null

    private var mThumbnails: List<Thumbnail>? = null

    private var mParams: String? = null

    fun getPlaylistId(): String? = mPlaylistId

    fun getTitle(): String? = mTitle

    fun getVideoId(): String? = mVideoId

    fun getSecondVideoId(): String? = mSecondVideoId

    fun getVideoCountText(): String? = mVideoCountText

    fun getVideoCountShortText(): String? = mVideoCountShortText

    fun getDescription(): String? = mDescription

    fun getThumbnailText(): String = "$mThumbnailText1 $mThumbnailText2"

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun getParams(): String? = mParams

    @Serializable
    internal data class JsonWire(
            val playlistId: String? = null,
            val navigationEndpoint: JsonWireNavigationEndpoint? = null,
            val title: JsonWireTitle? = null,
            val secondaryNavigationEndpoint: JsonWireSecondaryNavigationEndpoint? = null,
            val videoCountText: JsonWireVideoCountText? = null,
            val videoCountShortText: JsonWireVideoCountShortText? = null,
            val longBylineText: JsonWireLongBylineText? = null,
            val thumbnailText: JsonWireThumbnailText? = null,
            val thumbnailRenderer: JsonWireThumbnailRenderer? = null,
            val thumbnail: JsonWireThumbnail2? = null
    ) {

        @Serializable
        internal data class JsonWireWatchEndpoint(
                val playlistId: String? = null,
                val videoId: String? = null,
                val params: String? = null
        )

        @Serializable
        internal data class JsonWireNavigationEndpoint(
                val watchEndpoint: JsonWireWatchEndpoint? = null
        )

        @Serializable
        internal data class JsonWireRunsItem(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireTitle(
                val runs: List<JsonWireRunsItem?>? = null,
                val simpleText: String? = null
        )

        @Serializable
        internal data class JsonWireWatchEndpoint2(
                val videoId: String? = null
        )

        @Serializable
        internal data class JsonWireSecondaryNavigationEndpoint(
                val watchEndpoint: JsonWireWatchEndpoint2? = null
        )

        @Serializable
        internal data class JsonWireRunsItem2(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireVideoCountText(
                val runs: List<JsonWireRunsItem2?>? = null
        )

        @Serializable
        internal data class JsonWireRunsItem3(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireVideoCountShortText(
                val runs: List<JsonWireRunsItem3?>? = null
        )

        @Serializable
        internal data class JsonWireLongBylineText(
                val simpleText: String? = null
        )

        @Serializable
        internal data class JsonWireRunsItem4(
                val text: String? = null
        )

        @Serializable
        internal data class JsonWireThumbnailText(
                val runs: List<JsonWireRunsItem4?>? = null
        )

        @Serializable
        internal data class JsonWireThumbnail(
                val thumbnails: List<Thumbnail?>? = null
        )

        @Serializable
        internal data class JsonWirePlaylistVideoThumbnailRenderer(
                val thumbnail: JsonWireThumbnail? = null
        )

        @Serializable
        internal data class JsonWireThumbnailRenderer(
                val playlistVideoThumbnailRenderer: JsonWirePlaylistVideoThumbnailRenderer? = null
        )

        @Serializable
        internal data class JsonWireThumbnail2(
                val thumbnails: List<Thumbnail?>? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<RadioItem> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): RadioItem =
            RadioItem().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: RadioItem) {
            error("RadioItem is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.playlistId }.firstOrNull()
        val value1 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.playlistId }.firstOrNull()
        val value2 = value0 ?: value1
        value2?.let { mPlaylistId = it }
        val value3 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.videoId }.firstOrNull()
        value3?.let { mVideoId = it }
        val value4 = listOf(wire).mapNotNull { it?.title }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        val value5 = listOf(wire).mapNotNull { it?.title }.mapNotNull { it?.simpleText }.firstOrNull()
        val value6 = value4 ?: value5
        value6?.let { mTitle = it }
        val value7 = listOf(wire).mapNotNull { it?.secondaryNavigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.videoId }.firstOrNull()
        value7?.let { mSecondVideoId = it }
        val value8 = listOf(wire).mapNotNull { it?.videoCountText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        value8?.let { mVideoCountText = it }
        val value9 = listOf(wire).mapNotNull { it?.videoCountShortText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        value9?.let { mVideoCountShortText = it }
        val value10 = listOf(wire).mapNotNull { it?.longBylineText }.mapNotNull { it?.simpleText }.firstOrNull()
        value10?.let { mDescription = it }
        val value11 = listOf(wire).mapNotNull { it?.thumbnailText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.text }.firstOrNull()
        value11?.let { mThumbnailText1 = it }
        val value12 = listOf(wire).mapNotNull { it?.thumbnailText }.mapNotNull { it?.runs }.mapNotNull { it?.getOrNull(1) }.mapNotNull { it?.text }.firstOrNull()
        value12?.let { mThumbnailText2 = it }
        val value13 = listOf(wire).mapNotNull { it?.thumbnailRenderer }.mapNotNull { it?.playlistVideoThumbnailRenderer }.mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value14 = listOf(wire).mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value15 = value13 ?: value14
        val value16 = value15?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value16?.let { mThumbnails = it }
        val value17 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.params }.firstOrNull()
        value17?.let { mParams = it }
    }
}
