package com.liskovsoft.youtubeapi.videoinfo.models

import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath
import com.liskovsoft.googlecommon.common.models.V2.TextItem
import com.liskovsoft.googlecommon.common.models.items.Thumbnail
import com.liskovsoft.mediaserviceinterfaces.data.EndScreenItem
import com.liskovsoft.sharedutils.helpers.Helpers
import java.io.UnsupportedEncodingException
import java.net.URLDecoder

/**
 * A card of the end screen in the player response ($.endscreen.endscreenRenderer.elements[*].endscreenElementRenderer).<br></br>
 * Its kind comes from where it goes, not its style: a video, a playlist, a channel or a link.
 */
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

    @JsonPath("$.style")
    private var mStyle: String? = null

    @JsonPath("$.title")
    private var mTitle: TextItem? = null

    @JsonPath("$.metadata")
    private var mMetadata: TextItem? = null

    @JsonPath("$.thumbnailOverlays[0].thumbnailOverlayTimeStatusRenderer.text", "$.videoDuration", "$.playlistLength")
    private var mBadge: TextItem? = null

    @JsonPath("$.image.thumbnails[*]")
    private var mThumbnails: List<Thumbnail>? = null

    @JsonPath("$.endpoint.watchEndpoint.videoId")
    private var mVideoId: String? = null

    @JsonPath("$.endpoint.watchEndpoint.playlistId")
    private var mPlaylistId: String? = null

    @JsonPath("$.endpoint.browseEndpoint.browseId")
    private var mBrowseId: String? = null

    @JsonPath("$.endpoint.urlEndpoint.url")
    private var mUrl: String? = null

    @JsonPath("$.isSubscribe")
    private var mIsSubscribe = false

    @JsonPath("$.left")
    private var mLeft = 0f

    @JsonPath("$.top")
    private var mTop = 0f

    @JsonPath("$.width")
    private var mWidth = 0f

    @JsonPath("$.aspectRatio")
    private var mAspectRatio = 0f

    @JsonPath("$.startMs")
    private var mStartMs: String? = null

    @JsonPath("$.endMs")
    private var mEndMs: String? = null

    override fun getType(): Int {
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

    override fun getTitle(): String? {
        return mTitle?.let { Helpers.toString(it.getText()) }
    }

    override fun getMetadata(): String? {
        return mMetadata?.let { Helpers.toString(it.getText()) }
    }

    override fun getBadge(): String? {
        val type = getType()
        return if (mBadge != null && (type == EndScreenItem.TYPE_VIDEO || type == EndScreenItem.TYPE_PLAYLIST)) Helpers.toString(mBadge!!.getText()) else null
    }

    /**
     * The smallest image at least [MIN_IMAGE_WIDTH] wide, else the largest
     */
    override fun getImageUrl(): String? {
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

    override fun getVideoId(): String? {
        return mVideoId
    }

    override fun getPlaylistId(): String? {
        if (mPlaylistId != null) {
            return mPlaylistId
        }

        return if (mBrowseId != null && mBrowseId!!.startsWith(PLAYLIST_BROWSE_PREFIX)) mBrowseId!!.substring(PLAYLIST_BROWSE_PREFIX.length) else null
    }

    override fun getChannelId(): String? {
        return if (getType() == EndScreenItem.TYPE_CHANNEL) mBrowseId else null
    }

    override fun getUrl(): String? {
        return unwrapRedirect(mUrl)
    }

    override fun isSubscribe(): Boolean {
        return mIsSubscribe
    }

    override fun getLeft(): Float {
        return mLeft
    }

    override fun getTop(): Float {
        return mTop
    }

    override fun getWidth(): Float {
        return mWidth
    }

    override fun getAspectRatio(): Float {
        return mAspectRatio
    }

    override fun getStartMs(): Long {
        return parseMs(mStartMs)
    }

    override fun getEndMs(): Long {
        return parseMs(mEndMs)
    }
}
