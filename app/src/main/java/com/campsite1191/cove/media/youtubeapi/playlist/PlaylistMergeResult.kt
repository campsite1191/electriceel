package com.campsite1191.cove.media.youtubeapi.playlist

import java.util.Collections

/**
 * What merging a playlist kept on this device into one on YouTube did (see PlaylistServiceWrapper.mergeCachedPlaylist)
 */
class PlaylistMergeResult internal constructor(addedVideoIds: List<String>, existingCount: Int, failedCount: Int) {
    private val mAddedVideoIds: List<String> = Collections.unmodifiableList(addedVideoIds)
    private val mExistingCount: Int = existingCount
    private val mFailedCount: Int = failedCount

    /**
     * The videos added to the playlist on YouTube, e.g. to mark them as in Watch later in the app right away
     */
    fun getAddedVideoIds(): List<String> = mAddedVideoIds

    fun getAddedCount(): Int = mAddedVideoIds.size

    /**
     * The videos the playlist on YouTube had already: not added again
     */
    fun getExistingCount(): Int = mExistingCount

    /**
     * The videos YouTube refused, e.g. one deleted since, or the playlist is full (5000 videos at most)
     */
    fun getFailedCount(): Int = mFailedCount
}
