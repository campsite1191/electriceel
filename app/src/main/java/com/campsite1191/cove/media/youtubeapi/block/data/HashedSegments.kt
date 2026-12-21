package com.campsite1191.cove.media.youtubeapi.block.data

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

/**
 * One video of a hashed skipSegments answer: the full SHA-256 of its id, and its segments
 */
class HashedSegments {
    @JsonPath("$.videoID")
    private var mVideoId: String? = null

    @JsonPath("$.segments[*]")
    private var mSegments: List<Segment>? = null

    fun getVideoId(): String? = mVideoId

    fun getSegments(): List<Segment>? = mSegments
}
