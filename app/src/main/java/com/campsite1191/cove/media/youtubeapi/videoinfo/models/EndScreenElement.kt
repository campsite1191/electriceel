package com.campsite1191.cove.media.youtubeapi.videoinfo.models

import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.util.helpers.Helpers
import java.io.UnsupportedEncodingException
import java.net.URLDecoder
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * A card of the end screen in the player response ($.endscreen.endscreenRenderer.elements[*].endscreenElementRenderer).<br></br>
 * Its kind comes from where it goes, not its style: a video, a playlist, a channel or a link.
 */
@Serializable(with = EndScreenElement.JsonSerializer2::class)
class EndScreenElement : EndScreenItem {
    companion object {
        private const val STYLE_PLAYLIST = "PLAYLIST"

        // A playlist page, opened as a channel ("VL" + the playlist's id)
        private const val PLAYLIST_BROWSE_PREFIX = "VL"
        private const val REDIRECT_URL = "youtube.com/redirect"
        private const val REDIRECT_TARGET_PARAM = "q="

        // A card is up to a third of the screen wide: an image this wide is sharp on a 1080p screen
        private const val MIN_IMAGE_WIDTH = 640

        /**
         * A link goes through YouTube's redirect page, e.g. https://www.youtube.com/redirect?event=endscreen&redir_token=...&q=https%3A%2F%2Fexample.com%2F:
         * the site is its q parameter. An info card's link goes through it too (see InfoCardLockup).
         */
        @JvmStatic
        fun unwrapRedirect(url: String?): String? {
            if (url == null || !url.contains(REDIRECT_URL)) {
                return url
            }

            val queryStart = url.indexOf('?')

            if (queryStart == -1) {
                return url
            }

            for (param in url.substring(queryStart + 1).split("&")) {
                if (param.startsWith(REDIRECT_TARGET_PARAM)) {
                    try {
                        return URLDecoder.decode(param.substring(REDIRECT_TARGET_PARAM.length), "UTF-8")
                    } catch (e: UnsupportedEncodingException) {
                        return url
                    } catch (e: IllegalArgumentException) {
                        return url
                    }
                }
            }

            return url
        }

        private fun parseMs(ms: String?): Long {
            if (ms == null) {
                return -1
            }

            try {
                return ms.toLong()
            } catch (e: NumberFormatException) {
                return -1
            }
        }

        private fun isBetterImage(width: Int, bestWidth: Int): Boolean {
            val isWide = width >= MIN_IMAGE_WIDTH
            val isBestWide = bestWidth >= MIN_IMAGE_WIDTH

            if (isWide != isBestWide) {
                return isWide
            }

            return if (isWide) width < bestWidth else width > bestWidth
        }
    }

    private var mStyle: String? = null

    private var mTitle: TextItem? = null

    private var mMetadata: TextItem? = null

    private var mBadge: TextItem? = null

    private var mThumbnails: List<Thumbnail>? = null

    private var mVideoId: String? = null

    private var mPlaylistId: String? = null

    private var mBrowseId: String? = null

    private var mUrl: String? = null

    private var mIsSubscribe = false

    private var mLeft = 0f

    private var mTop = 0f

    private var mWidth = 0f

    private var mAspectRatio = 0f

    private var mStartMs: String? = null

    private var mEndMs: String? = null

    override val type: Int get() {
        if (mUrl != null) {
            return EndScreenItem.TYPE_LINK
        }

        if (mVideoId != null) {
            return if (STYLE_PLAYLIST == mStyle && mPlaylistId != null) EndScreenItem.TYPE_PLAYLIST else EndScreenItem.TYPE_VIDEO
        }

        if (mBrowseId != null) {
            return if (mBrowseId!!.startsWith(PLAYLIST_BROWSE_PREFIX)) EndScreenItem.TYPE_PLAYLIST else EndScreenItem.TYPE_CHANNEL
        }

        return -1
    }

    override val title: String? get() {
        return mTitle?.let { Helpers.toString(it.getText()) }
    }

    override val metadata: String? get() {
        return mMetadata?.let { Helpers.toString(it.getText()) }
    }

    override val badge: String? get() {
        val type = type
        return if (mBadge != null && (type == EndScreenItem.TYPE_VIDEO || type == EndScreenItem.TYPE_PLAYLIST)) Helpers.toString(mBadge!!.getText()) else null
    }

    /**
     * The smallest image at least [MIN_IMAGE_WIDTH] wide, else the largest
     */
    override val imageUrl: String? get() {
        val thumbnails = mThumbnails ?: return null
        var result: Thumbnail? = null

        for (thumbnail in thumbnails) {
            if (thumbnail == null || thumbnail.getUrl() == null) {
                continue
            }

            if (result == null || isBetterImage(thumbnail.getWidth(), result.getWidth())) {
                result = thumbnail
            }
        }

        return result?.getUrl()
    }

    override val videoId: String? get() {
        return mVideoId
    }

    override val playlistId: String? get() {
        if (mPlaylistId != null) {
            return mPlaylistId
        }

        return if (mBrowseId != null && mBrowseId!!.startsWith(PLAYLIST_BROWSE_PREFIX)) mBrowseId!!.substring(PLAYLIST_BROWSE_PREFIX.length) else null
    }

    override val channelId: String? get() {
        return if (type == EndScreenItem.TYPE_CHANNEL) mBrowseId else null
    }

    override val url: String? get() {
        return unwrapRedirect(mUrl)
    }

    override val isSubscribe: Boolean get() {
        return mIsSubscribe
    }

    override val left: Float get() {
        return mLeft
    }

    override val top: Float get() {
        return mTop
    }

    override val width: Float get() {
        return mWidth
    }

    override val aspectRatio: Float get() {
        return mAspectRatio
    }

    override val startMs: Long get() {
        return parseMs(mStartMs)
    }

    override val endMs: Long get() {
        return parseMs(mEndMs)
    }

    @Serializable
    internal data class JsonWire(
            val style: String? = null,
            val title: TextItem? = null,
            val metadata: TextItem? = null,
            val thumbnailOverlays: List<JsonWireThumbnailOverlaysItem?>? = null,
            val videoDuration: TextItem? = null,
            val playlistLength: TextItem? = null,
            val image: JsonWireImage? = null,
            val endpoint: JsonWireEndpoint? = null,
            val isSubscribe: Boolean? = null,
            val left: Float? = null,
            val top: Float? = null,
            val width: Float? = null,
            val aspectRatio: Float? = null,
            val startMs: String? = null,
            val endMs: String? = null
    ) {

        @Serializable
        internal data class JsonWireThumbnailOverlayTimeStatusRenderer(
                val text: TextItem? = null
        )

        @Serializable
        internal data class JsonWireThumbnailOverlaysItem(
                val thumbnailOverlayTimeStatusRenderer: JsonWireThumbnailOverlayTimeStatusRenderer? = null
        )

        @Serializable
        internal data class JsonWireImage(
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
        internal data class JsonWireEndpoint(
                val watchEndpoint: JsonWireWatchEndpoint? = null,
                val browseEndpoint: JsonWireBrowseEndpoint? = null,
                val urlEndpoint: JsonWireUrlEndpoint? = null
        )
    }

    internal object JsonSerializer2 : KSerializer<EndScreenElement> {
        override val descriptor: SerialDescriptor = JsonWire.serializer().descriptor
        override fun deserialize(decoder: Decoder): EndScreenElement =
            EndScreenElement().also { it.applyWire(JsonWire.serializer().deserialize(decoder)) }
        override fun serialize(encoder: Encoder, value: EndScreenElement) {
            error("EndScreenElement is decode-only")
        }
    }

    private fun applyWire(wire: JsonWire) {
        val value0 = listOf(wire).mapNotNull { it?.style }.firstOrNull()
        value0?.let { mStyle = it }
        val value1 = listOf(wire).mapNotNull { it?.title }.firstOrNull()
        value1?.let { mTitle = it }
        val value2 = listOf(wire).mapNotNull { it?.metadata }.firstOrNull()
        value2?.let { mMetadata = it }
        val value3 = listOf(wire).mapNotNull { it?.thumbnailOverlays }.mapNotNull { it?.getOrNull(0) }.mapNotNull { it?.thumbnailOverlayTimeStatusRenderer }.mapNotNull { it?.text }.firstOrNull()
        val value4 = listOf(wire).mapNotNull { it?.videoDuration }.firstOrNull()
        val value5 = listOf(wire).mapNotNull { it?.playlistLength }.firstOrNull()
        val value6 = value3 ?: value4
        val value7 = value6 ?: value5
        value7?.let { mBadge = it }
        val value8 = listOf(wire).mapNotNull { it?.image }.mapNotNull { it?.thumbnails }.flatMap { it ?: emptyList() }.takeIf { it.isNotEmpty() }
        val value9 = value8?.filterNotNull()?.takeIf { it.isNotEmpty() }
        value9?.let { mThumbnails = it }
        val value10 = listOf(wire).mapNotNull { it?.endpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.videoId }.firstOrNull()
        value10?.let { mVideoId = it }
        val value11 = listOf(wire).mapNotNull { it?.endpoint }.mapNotNull { it?.watchEndpoint }.mapNotNull { it?.playlistId }.firstOrNull()
        value11?.let { mPlaylistId = it }
        val value12 = listOf(wire).mapNotNull { it?.endpoint }.mapNotNull { it?.browseEndpoint }.mapNotNull { it?.browseId }.firstOrNull()
        value12?.let { mBrowseId = it }
        val value13 = listOf(wire).mapNotNull { it?.endpoint }.mapNotNull { it?.urlEndpoint }.mapNotNull { it?.url }.firstOrNull()
        value13?.let { mUrl = it }
        val value14 = listOf(wire).mapNotNull { it?.isSubscribe }.firstOrNull()
        value14?.let { mIsSubscribe = it }
        val value15 = listOf(wire).mapNotNull { it?.left }.firstOrNull()
        value15?.let { mLeft = it }
        val value16 = listOf(wire).mapNotNull { it?.top }.firstOrNull()
        value16?.let { mTop = it }
        val value17 = listOf(wire).mapNotNull { it?.width }.firstOrNull()
        value17?.let { mWidth = it }
        val value18 = listOf(wire).mapNotNull { it?.aspectRatio }.firstOrNull()
        value18?.let { mAspectRatio = it }
        val value19 = listOf(wire).mapNotNull { it?.startMs }.firstOrNull()
        value19?.let { mStartMs = it }
        val value20 = listOf(wire).mapNotNull { it?.endMs }.firstOrNull()
        value20?.let { mEndMs = it }
    }
}
