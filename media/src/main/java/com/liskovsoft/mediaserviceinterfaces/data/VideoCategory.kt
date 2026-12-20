package com.liskovsoft.mediaserviceinterfaces.data

/**
 * The category the uploader picked for the video and the topics YouTube found in it
 */
interface VideoCategory {
    /**
     * In English (e.g. "Music"), empty when the video has none
     */
    fun getCategory(): String

    /**
     * Wikipedia page names (e.g. "Music", "Video_game_culture"), empty when the video has none.<br/>
     * Null when they weren't looked up: only the Data API has them.
     */
    fun getTopics(): List<String>?
}
