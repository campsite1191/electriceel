package com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper

class GridTab {
    @JsonPath("$.title")
    private var mTitle: String? = null

    @JsonPath("$.accessibility.accessibilityData.label")
    private var mTitleAlt: String? = null

    @JsonPath("$.thumbnail.thumbnails[*]")
    private var mThumbnails: List<Thumbnail>? = null

    @JsonPath("$.endpoint.browseEndpoint.browseId")
    private var mBrowseId: String? = null

    /**
     * Not used
     */
    @JsonPath("$.endpoint.browseEndpoint.params")
    private var mParams: String? = null

    @JsonPath(
        "$.content.tvSurfaceContentRenderer.content.gridRenderer.items[*]",
        "$.contents[0].itemSectionRenderer.contents[*]" // web history section format (with ability to remove any item)
    )
    private var mItemWrappers: List<ItemWrapper>? = null

    /**
     * Used in continue Tabs
     */
    @JsonPath(
        "$.content.tvSurfaceContentRenderer.content.gridRenderer.continuations[0].nextContinuationData.continuation",
        "$.continuations[0].nextContinuationData.continuation" // web history section format (with ability to remove any item)
    )
    private var mNextPageKey: String? = null

    /**
     * Used in query User Library: Playlist, Watch Later, My videos
     */
    @JsonPath("$.content.tvSurfaceContentRenderer.continuation.reloadContinuationData.continuation")
    private var mReloadPageKey: String? = null

    /**
     * Marks tab after that should come Playlists
     */
    @JsonPath("$.unselectable")
    private var mUnselectable: Boolean = false

    /**
     * Channel mark that there is new content available
     */
    @JsonPath("$.presentationStyle.style")
    private var mPresentationStyle: String? = null

    fun getTitle(): String? = mTitle

    fun getTitleAlt(): String? = mTitleAlt

    fun getThumbnails(): List<Thumbnail>? = mThumbnails

    fun getBrowseId(): String? = mBrowseId

    fun getNextPageKey(): String? = mNextPageKey

    fun getReloadPageKey(): String? = mReloadPageKey

    fun getParams(): String? = mParams

    fun isUnselectable(): Boolean = mUnselectable

    fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers

    fun hasNewContent(): Boolean = PRESENTATION_NEW_CONTENT == mPresentationStyle

    override fun equals(obj: Any?): Boolean {
        if (obj is GridTab) {
            return Helpers.equals(mTitle, obj.getTitle()) &&
                Helpers.equals(mReloadPageKey, obj.getReloadPageKey()) &&
                Helpers.equals(mNextPageKey, obj.getNextPageKey())
        }

        return false
    }

    companion object {
        private const val PRESENTATION_NEW_CONTENT = "NEW_CONTENT"
    }
}
