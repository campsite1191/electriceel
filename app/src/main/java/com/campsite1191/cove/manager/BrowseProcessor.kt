package com.campsite1191.cove.manager

import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup

interface BrowseProcessor {
    fun interface OnItemReady {
        fun onItemReady(video: Video)
    }

    fun process(videoGroup: VideoGroup?)

    fun dispose()
}
