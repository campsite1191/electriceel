package com.campsite1191.cove.media.youtubeapi.common.models.V2

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail
import com.campsite1191.cove.sharedutils.helpers.Helpers

class TileItem {
    @JsonPath("$.style")
    private var mStyle: String? = null

    @JsonPath(
        "$.header.tileHeaderRenderer",
        "$.header.trackTileHeaderRenderer" // Music playlist
    )
    private var mHeader: Header? = null

    @JsonPath(
        "$.metadata.tileMetadataRenderer",
        "$.header.tileHeaderRenderer.thumbnailOverlays[0].tileMetadataRenderer" // V4 search metadata
    )
    private var mMetadata: Metadata? = null

    @JsonPath(
        "$.onSelectCommand.reelWatchEndpoint.videoId", // short
        "$.onSelectCommand.watchEndpoint.videoId", // regular video
        "$.onSelectCommand.showMenuCommand.contentId" // rent movie
    )
    private var mVideoId: String? = null

    @JsonPath("$.onSelectCommand.watchEndpoint.startTimeSeconds")
    private var mStartTimeSeconds: Int = 0

    @JsonPath(
        "$.onSelectCommand.watchEndpoint.playlistId",
        "$.onSelectCommand.watchPlaylistEndpoint.playlistId"
    )
    private var mPlaylistId: String? = null

    @JsonPath(
        // New videos row in Music section
        "$.menu.menuRenderer.items[*].menuNavigationItemRenderer.navigationEndpoint.watchEndpoint.videoId",
        "$.onLongPressCommand.showMenuCommand.menu.menuRenderer.items[*].menuNavigationItemRenderer.navigationEndpoint.watchEndpoint.videoId" // v2 feedback token
    )
    private var mVideoIds: List<String>? = null

    @JsonPath(
        // New videos row in Music section
        "$.menu.menuRenderer.items[*].menuNavigationItemRenderer.navigationEndpoint.watchEndpoint.playlistId",
        "$.onLongPressCommand.showMenuCommand.menu.menuRenderer.items[*].menuNavigationItemRenderer.navigationEndpoint.watchEndpoint.playlistId" // v2 feedback token
    )
    private var mPlaylistIds: List<String>? = null

    @JsonPath("$.onSelectCommand.browseEndpoint.params")
    private var mPlaylistParams: String? = null

    @JsonPath("$.onSelectCommand.browseEndpoint.browseId")
    private var mChannelId: String? = null

    @JsonPath("$.onSelectCommand.browseEndpoint.pageAnimation.preloadPageConfig.ghostState")
    private var mGhostState: String? = null

    @JsonPath("$.contentType")
    private var mContentType: String? = null

    @JsonPath(
        "$.menu.menuRenderer.items[*].menuServiceItemRenderer.serviceEndpoint.feedbackEndpoint.feedbackToken",
        "$.onLongPressCommand.showMenuCommand.menu.menuRenderer.items[*].menuServiceItemRenderer.serviceEndpoint.feedbackEndpoint.feedbackToken" // v2 feedback token
    )
    private var mFeedbackToken: List<String>? = null

    fun getHeader(): Header? = mHeader

    fun getMetadata(): Metadata? = mMetadata

    fun getVideoId(): String? = mVideoId ?: ServiceHelper.getFirst(mVideoIds)

    fun getTitle(): String? = mMetadata?.getTitle() ?: mHeader?.getTitle()

    /**
     * Not the members' badge: the card has its own label for it (see #getMembersLabel)
     */
    fun getDescBadgeText(): String? {
        val label = mMetadata?.getBadgeLabels()?.get(0)
        val membersLabel = getMembersLabel()

        return if (membersLabel != null && membersLabel == label) null else label
    }

    /**
     * See MediaItem#getMembersLabel
     */
    fun getMembersLabel(): String? = mMetadata?.getMembersLabel()

    fun getUserName(): String? = mMetadata?.getUserName()

    fun getPublishedTime(): String? = mMetadata?.getPublishedTime()

    fun getViewCountText(): CharSequence? = mMetadata?.getViewCountText()

    fun getUpcomingEventText(): String? = null

    fun getThumbnails(): List<Thumbnail>? = mHeader?.getThumbnails()

    fun getBadgeText(): String? = mHeader?.getBadgeText()

    fun getPercentWatched(): Int = mHeader?.getPercentWatched() ?: -1

    fun getStartTimeSeconds(): Int = mStartTimeSeconds

    fun getRichThumbnailUrl(): String? = mHeader?.getMovingThumbnailUrl()

    fun getChannelId(): String? = mChannelId

    fun getPlaylistIndex(): Int = 0

    fun getPlaylistId(): String? = mPlaylistId ?: ServiceHelper.getFirst(mPlaylistIds)

    fun getPlaylistParams(): String? = mPlaylistParams

    fun isLive(): Boolean = Helpers.equalsAny(BADGE_STYLE_LIVE, *getBadgeStyles())

    fun isUpcoming(): Boolean = Helpers.equalsAny(BADGE_STYLE_UPCOMING, *getBadgeStyles())

    fun isMovie(): Boolean = Helpers.equalsAny(BADGE_STYLE_MOVIE, *getBadgeStyles())

    fun isShorts(): Boolean = Helpers.equalsAny(BADGE_STYLE_SHORTS, *getBadgeStyles()) || TILE_STYLE_SHORTS == mStyle

    fun isShow(): Boolean {
        // On Home a show is a video tile (its latest episode) that opens the show page
        return GHOST_STATE_SHOW_PAGE == mGhostState || mHeader?.getBadgeIconType() == BADGE_ICON_SHOW
    }

    fun getFeedbackToken(): String? = ServiceHelper.getFirst(mFeedbackToken)

    fun getClickTrackingParams(): String? = null

    fun getContentType(): String = mContentType ?: CONTENT_TYPE_UNDEFINED

    private fun getBadgeStyles(): Array<String> {
        val headerBadge = mHeader?.getBadgeStyle()
        val metadataBadge = mMetadata?.getBadgeStyles()

        val result = mutableListOf<String>()

        if (headerBadge != null) {
            result.add(headerBadge)
        }

        if (metadataBadge != null) {
            result.addAll(metadataBadge)
        }

        return result.toTypedArray()
    }

    companion object {
        const val CONTENT_TYPE_UNDEFINED = "UNDEFINED"
        const val CONTENT_TYPE_CHANNEL = "TILE_CONTENT_TYPE_CHANNEL"
        const val CONTENT_TYPE_PLAYLIST = "TILE_CONTENT_TYPE_PLAYLIST"
        const val CONTENT_TYPE_VIDEO = "TILE_CONTENT_TYPE_VIDEO"
        private const val BADGE_STYLE_LIVE = "LIVE"
        private const val BADGE_STYLE_SHORTS = "SHORTS"
        private const val BADGE_STYLE_UPCOMING = "UPCOMING"
        private const val BADGE_STYLE_DEFAULT = "DEFAULT"
        private const val BADGE_STYLE_MOVIE = "BADGE_STYLE_TYPE_YPC"
        private const val TILE_STYLE_SHORTS = "TILE_STYLE_YTLR_SHORTS"

        // A show (podcast). Unlike its "N episodes" badge, these aren't translated.
        private const val GHOST_STATE_SHOW_PAGE = "GHOST_STATE_EPISODIC_SHOW_PAGE" // the show page it opens
        private const val BADGE_ICON_SHOW = "BROADCAST" // the icon of the episode count of some (a playlist has PLAYLISTS, a live LIVE)
    }
}
