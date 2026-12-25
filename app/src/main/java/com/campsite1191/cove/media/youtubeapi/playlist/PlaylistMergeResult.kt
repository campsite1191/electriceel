package com.campsite1191.cove.media.youtubeapi.playlist

/**
 * What merging a playlist kept on this device into one on YouTube did (see PlaylistServiceWrapper.mergeCachedPlaylist)
 */
class PlaylistMergeResult internal constructor(addedVideoIds: List<String>, existingCount: Int, failedCount: Int) {
    private val addedVideoIdsValue: List<String> = addedVideoIds.toList()
    private val existingCountValue: Int = existingCount
    private val failedCountValue: Int = failedCount

    /**
     * The videos added to the playlist on YouTube, e.g. to mark them as in Watch later in the app right away
     */
    val addedVideoIds: List<String> get() = addedVideoIdsValue

    val addedCount: Int get() = addedVideoIdsValue.size

    /**
     * The videos the playlist on YouTube had already: not added again
     */
    val existingCount: Int get() = existingCountValue

    /**
     * The videos YouTube refused, e.g. one deleted since, or the playlist is full (5000 videos at most)
     */
    val failedCount: Int get() = failedCountValue
}
