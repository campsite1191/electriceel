package com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video

/**
 * Stable keys for a list of videos in a lazy list: their ids, numbered when one repeats (a lazy
 * list's keys must be unique and saveable). An item without an id falls back to its index.
 */
fun videoKeys(videos: List<Video>): List<String> {
    val seen = HashMap<String, Int>()

    return videos.mapIndexed { index, video ->
        val id = video.videoId ?: return@mapIndexed "i$index"
        val count = (seen[id] ?: 0) + 1
        seen[id] = count
        if (count == 1) id else "$id#$count"
    }
}
