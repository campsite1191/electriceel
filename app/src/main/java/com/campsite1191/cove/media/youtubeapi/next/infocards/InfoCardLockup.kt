package com.campsite1191.cove.media.youtubeapi.next.infocards

import com.campsite1191.cove.media.googlecommon.common.models.items.TextItem
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail
import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.EndScreenElement
import com.campsite1191.cove.util.helpers.Helpers
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * The card an info card opens: structuredDescriptionVideoLockupRenderer (a video), structuredDescriptionChannelLockupRenderer (a
 * channel) or mediaLockupRenderer (a link). Its kind comes from where it goes, as an end screen card's does (see EndScreenElement).
 */
@Serializable(with = InfoCardLockup.JsonSerializer2::class)
class InfoCardLockup {
    companion object {
        // A playlist page, opened as a channel ("VL" + the playlist's id)
        private const val PLAYLIST_BROWSE_PREFIX = "VL"
    }

    private var mTitle: TextItem? = null

    // The author of a video ("by ..."), the subscribers of a channel, the description of a link
    private var mMetadata: TextItem? = null

    private var mLength: TextItem? = null

    private var mThumbnails: List<Thumbnail?>? = null

    private var mVideoId: String? = null

    private var mPlaylistId: String? = null

    private var mBrowseId: String? = null

    private var mUrl: String? = null

    /**
     * One of the InfoCardItem.TYPE_* constants, -1 when it goes nowhere this knows
     */
    fun getType(): Int {
        if (mUrl != null) {
            return InfoCardItem.TYPE_LINK
        }

        if (mVideoId != null) {
            return if (mPlaylistId != null) InfoCardItem.TYPE_PLAYLIST else InfoCardItem.TYPE_VIDEO
        }

        val browseId = mBrowseId

        if (browseId != null) {
            return if (browseId.startsWith(PLAYLIST_BROWSE_PREFIX)) InfoCardItem.TYPE_PLAYLIST else InfoCardItem.TYPE_CHANNEL
        }

        return -1
    }

    fun getTitle(): String? = mTitle?.let { Helpers.toString(it.getText()) }

    fun getMetadata(): String? = mMetadata?.let { Helpers.toString(it.getText()) }

    fun getBadge(): String? {
        val length = mLength

        return if (length != null && getType() == InfoCardItem.TYPE_VIDEO) Helpers.toString(length.getText()) else null
    }

    /**
     * The largest image: they're all small (at most 224 px wide), for a thumbnail in a list
     */
    fun getImageUrl(): String? {
        val thumbnails = mThumbnails ?: return null

        var result: Thumbnail? = null

        for (thumbnail in thumbnails) {
            if (thumbnail != null && thumbnail.getUrl() != null && (result == null || thumbnail.getWidth() > result.getWidth())) {
                result = thumbnail
            }
        }

        return result?.getUrl()
    }

    fun getVideoId(): String? = mVideoId

    fun getPlaylistId(): String? {
        if (mPlaylistId != null) {
            return mPlaylistId
        }

        val browseId = mBrowseId

        return if (browseId != null && browseId.startsWith(PLAYLIST_BROWSE_PREFIX)) browseId.substring(PLAYLIST_BROWSE_PREFIX.length) else null
    }

    fun getChannelId(): String? = if (getType() == InfoCardItem.TYPE_CHANNEL) mBrowseId else null

    /**
     * The site itself, not YouTube's redirect to it
     */
    fun getUrl(): String? = EndScreenElement.unwrapRedirect(mUrl)

    @Serializable
    internal data class JsonWire(
            val title: TextItem? = null,
            val shortBylineText: TextItem? = null,
            val subscriberCountText: TextItem? = null,
            val subtitle: TextItem? = null,
            val lengthText: TextItem? = null,
            val thumbnail: JsonWireThumbnail? = null,
            val thumbnailDetails: JsonWireThumbnailDetails? = null,
            val navigationEndpoint: JsonWireNavigationEndpoint? = null,
            val endpoint: JsonWireEndpoint? = null
    ) {

        @Serializable
        internal data class JsonWireThumbnail(
                val thumbnails: List<Thumbnail?>? = null
        )

        @Serializable
        internal data class JsonWireThumbnailDetails(
                val thumbnails: List<Thumbnail?>? = null
        )

        @Serializable
        internal data class JsonWireWatchEndpoint(
                val videoId: String? = null,
                val playlistId: String? = null
        )

        @Serializable
        internal data class JsonWireBrowseEndpoint(
                val browseId: String? = null
        )

        @Serializable
        internal data class JsonWireUrlEndpoint(
                val url: String? = null
        )

        @Serializable
        internal data class JsonWireNavigationEndpoint(
                val watchEndpoint: JsonWireWatchEndpoint? = null,
                val browseEndpoint: JsonWireBrowseEndpoint? = null,
                val urlEndpoint: JsonWireUrlEndpoint? = null
        )

        @Serializable
        internal data class JsonWireWatchEndpoint2(
                val videoId: String? = null,
                val playlistId: String? = null
        )

        @Serializable
        internal data class JsonWireBrowseEndpoint2(
                val browseId: String? = null
        )

        @Serializable
        internal data class JsonWireUrlEndpoint2(
                val url: String? = null
        )

        @Serializable
        internal data class JsonWireEndpoint(
                val watchEndpoint: JsonWireWatchEndpoint2? = null,
                val browseEndpoint: JsonWireBrowseEndpoint2? = null,
                val urlEndpoint: JsonWireUrlEndpoint2? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<InfoCardLockup> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): InfoCardLockup =
            InfoCardLockup().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: InfoCardLockup) {
            error("InfoCardLockup is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.title }.firstOrNull()
        value0?.let { mTitle = it }
        val value1 = listOf(wire).mapNotNull { it?.shortBylineText }.firstOrNull()
        val value2 = listOf(wire).mapNotNull { it?.subscriberCountText }.firstOrNull()
        val value3 = listOf(wire).mapNotNull { it?.subtitle }.firstOrNull()
        val value4 = value1 ?: value2
        val value5 = value4 ?: value3
        value5?.let { mMetadata = it }
        val value6 = listOf(wire).mapNotNull { it?.lengthText }.firstOrNull()
        value6?.let { mLength = it }
        val value7 = listOf(wire).mapNotNull { it?.thumbnail }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value8 = listOf(wire).mapNotNull { it?.thumbnailDetails }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value9 = value7 ?: value8
        val value10 = value9?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value10?.let { mThumbnails = it }
        val value11 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.videoId }.firstOrNull()
        val value12 = listOf(wire).mapNotNull { it?.endpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.videoId }.firstOrNull()
        val value13 = value11 ?: value12
        value13?.let { mVideoId = it }
        val value14 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.playlistId }.firstOrNull()
        val value15 = listOf(wire).mapNotNull { it?.endpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.playlistId }.firstOrNull()
        val value16 = value14 ?: value15
        value16?.let { mPlaylistId = it }
        val value17 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        val value18 = listOf(wire).mapNotNull { it?.endpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        val value19 = value17 ?: value18
        value19?.let { mBrowseId = it }
        val value20 = listOf(wire).mapNotNull { it?.navigationEndpoint }.mapNotNull { it?.urlEndpoint }.mapNotNull { it?.url }.firstOrNull()
        val value21 = listOf(wire).mapNotNull { it?.endpoint }.mapNotNull { it?.urlEndpoint }.mapNotNull { it?.url }.firstOrNull()
        val value22 = value20 ?: value21
        value22?.let { mUrl = it }
    }
}
