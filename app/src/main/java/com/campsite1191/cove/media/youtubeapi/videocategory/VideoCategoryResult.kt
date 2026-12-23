package com.campsite1191.cove.media.youtubeapi.videocategory

import kotlinx.serialization.Serializable

/**
 * The part of the player response that holds the category, the publish date, whether the video is a live stream, its channel's
 * name and its view count
 */
@Serializable
internal data class VideoCategoryResult(
    val microformat: Microformat? = null,
    val videoDetails: VideoDetails? = null
) {
    @Serializable
    data class Microformat(
        val playerMicroformatRenderer: PlayerMicroformatRenderer? = null
    )

    @Serializable
    data class PlayerMicroformatRenderer(
        val category: String? = null, // e.g. "Music", in English whatever the language
        val publishDate: String? = null, // e.g. "2026-09-27T09:00:14-07:00"
        val uploadDate: String? = null,
        // A live stream or a premiere
        val liveBroadcastDetails: LiveBroadcastDetails? = null
    )

    @Serializable
    data class LiveBroadcastDetails(
        val isLiveNow: Boolean? = null
    )

    @Serializable
    data class VideoDetails(
        val isLiveContent: Boolean? = null, // a live stream, live or ended. A premiere isn't one.
        val isUpcoming: Boolean? = null,
        // The channel's name
        val author: String? = null,
        // A number in a string, e.g. "1234567"
        val viewCount: String? = null
    )
}
