package com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper
import java.util.Collections

/**
 * Used in many places: history, subscribed content continuation and channel updates browsing
 */
class GridTabContinuation {
    @JsonPath(
        "$.continuationContents.gridContinuation.items[*]", // other grid like history, subscriptions
        "$.continuationContents.tvSurfaceContentContinuation.content.gridRenderer.items[*]", // user playlist
        "$.continuationContents.sectionListContinuation.contents[0].itemSectionRenderer.contents[*]" // web client version history (with remove from history)
    )
    private var mItemWrappers: List<ItemWrapper>? = null

    @JsonPath(
        "$.continuationContents.gridContinuation.continuations[0].nextContinuationData.continuation", // other grid like history, subscriptions
        "$.continuationContents.tvSurfaceContentContinuation.content.gridRenderer.continuations[0].nextContinuationData.continuation", // user playlist
        "$.continuationContents.sectionListContinuation.continuations[0].nextContinuationData.continuation" // web client version history (with remove from history)
    )
    private var mNextPageKey: String? = null

    /**
     * Subscribed channel updates with button on top<br></br>
     * May have multiple buttons like "Play all", "Visit channel"
     */
    @JsonPath("$.continuationContents.tvSurfaceContentContinuation.header.tvSurfaceHeaderRenderer.buttons[*].buttonRenderer")
    private var mChannelButtons: List<ChannelButton>? = null

    /**
     * Generic button when channel has no content.
     */
    @JsonPath("$.continuationContents.tvSurfaceContentContinuation.content.genericPromoRenderer.actionButton.buttonRenderer")
    private var mEmptyChannelButton: ChannelButton? = null

    /**
     * Generic wrapper if there's no continuation content
     */
    @JsonPath("$.responseContext.visitorData")
    private var mVisitorData: String? = null

    fun getNextPageKey(): String? = mNextPageKey

    fun setNextPageKey(nextPageKey: String?) {
        mNextPageKey = nextPageKey
    }

    fun getItemWrappers(): List<ItemWrapper>? = mItemWrappers

    fun setItemWrappers(itemWrappers: List<ItemWrapper>?) {
        mItemWrappers = itemWrappers
    }

    fun getChannelButtons(): List<ChannelButton>? {
        val channelButtons = mChannelButtons
        if (channelButtons != null) {
            return channelButtons
        }

        // Generic button when channel has no content
        val emptyChannelButton = mEmptyChannelButton
        if (emptyChannelButton != null) {
            return Collections.singletonList(emptyChannelButton)
        }

        return null
    }

    /**
     * Channel GridTab contains channel id and other stuff
     */
    fun getBrowseId(): String? {
        getChannelButtons()?.forEach { button ->
            button.getBrowseId()?.let { return it }
        }

        return null
    }

    /**
     * Could be used as a playlistId replacement
     */
    fun getParams(): String? {
        getChannelButtons()?.forEach { button ->
            button.getParams()?.let { return it }
        }

        return null
    }

    /**
     * Channel GridTab contains channel id and other stuff
     */
    fun getCanonicalBaseUrl(): String? {
        getChannelButtons()?.forEach { button ->
            button.getCanonicalBaseUrl()?.let { return it }
        }

        return null
    }

    fun getVisitorData(): String? = mVisitorData
}
