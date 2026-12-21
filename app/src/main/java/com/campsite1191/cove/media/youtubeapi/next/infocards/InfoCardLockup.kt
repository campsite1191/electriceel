package com.campsite1191.cove.media.youtubeapi.next.infocards

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail
import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.videoinfo.models.EndScreenElement

/**
 * The card an info card opens: structuredDescriptionVideoLockupRenderer (a video), structuredDescriptionChannelLockupRenderer (a
 * channel) or mediaLockupRenderer (a link). Its kind comes from where it goes, as an end screen card's does (see EndScreenElement).
 */
class InfoCardLockup {
    companion object {
        // A playlist page, opened as a channel ("VL" + the playlist's id)
        private const val PLAYLIST_BROWSE_PREFIX = "VL"
    }

    @JsonPath("$.title")
    private var mTitle: TextItem? = null

    // The author of a video ("by ..."), the subscribers of a channel, the description of a link
    @JsonPath("$.shortBylineText", "$.subscriberCountText", "$.subtitle")
    private var mMetadata: TextItem? = null

    @JsonPath("$.lengthText")
    private var mLength: TextItem? = null

    @JsonPath("$.thumbnail.thumbnails[*]", "$.thumbnailDetails.thumbnails[*]")
    private var mThumbnails: List<Thumbnail?>? = null

    @JsonPath("$.navigationEndpoint.watchEndpoint.videoId", "$.endpoint.watchEndpoint.videoId")
    private var mVideoId: String? = null

    @JsonPath("$.navigationEndpoint.watchEndpoint.playlistId", "$.endpoint.watchEndpoint.playlistId")
    private var mPlaylistId: String? = null

    @JsonPath("$.navigationEndpoint.browseEndpoint.browseId", "$.endpoint.browseEndpoint.browseId")
    private var mBrowseId: String? = null

    @JsonPath("$.navigationEndpoint.urlEndpoint.url", "$.endpoint.urlEndpoint.url")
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
}
