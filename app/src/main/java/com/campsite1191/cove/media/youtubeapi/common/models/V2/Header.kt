package com.campsite1191.cove.media.youtubeapi.common.models.V2

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail
import com.campsite1191.cove.sharedutils.helpers.Helpers

class Header {
    @JsonPath("$.thumbnail.thumbnails[*]")
    private var mThumbnails: List<Thumbnail>? = null

    @JsonPath("$.thumbnailOverlays[*].thumbnailOverlayTimeStatusRenderer.text")
    private var mBadgeText: List<TextItem>? = null

    @JsonPath("$.thumbnailOverlays[*].thumbnailOverlayResumePlaybackRenderer.percentDurationWatched")
    private var mPercentWatched: List<Int>? = null

    @JsonPath("$.thumbnailOverlays[*].thumbnailOverlayTimeStatusRenderer.style")
    private var mBadgeStyle: List<String>? = null

    @JsonPath("$.thumbnailOverlays[*].thumbnailOverlayTimeStatusRenderer.icon.iconType")
    private var mBadgeIconType: List<String>? = null

    @JsonPath(
        "$.onFocusThumbnail.thumbnails[0].url", // v2
        "$.movingThumbnail.thumbnails[0].url" // v1
    )
    private var mMovingThumbnailUrl: String? = null

    @JsonPath("$.title")
    private var mTitle: TextItem? = null

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun getBadgeText(): String? = mBadgeText?.let { Helpers.toString(it[0].getText()) }

    fun getPercentWatched(): Int = mPercentWatched?.get(0) ?: -1

    fun getBadgeStyle(): String? = mBadgeStyle?.get(0)

    /**
     * E.g. PLAYLISTS
     */
    fun getBadgeIconType(): String? = mBadgeIconType?.get(0)

    /**
     * Animated thumbnail preview in webp format
     */
    fun getMovingThumbnailUrl(): String? = mMovingThumbnailUrl

    fun getTitle(): String? = mTitle?.let { Helpers.toString(it.getText()) }
}
