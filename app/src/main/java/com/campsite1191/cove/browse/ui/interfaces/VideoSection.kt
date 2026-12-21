package com.campsite1191.cove.browse.ui.interfaces

import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup

interface VideoSection : Section {
    fun update(group: VideoGroup)

    val position: Int

    fun setPosition(index: Int)

    fun selectItem(item: Video?)
}
