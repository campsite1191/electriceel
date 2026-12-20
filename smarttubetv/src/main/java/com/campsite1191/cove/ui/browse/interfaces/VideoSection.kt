package com.campsite1191.cove.ui.browse.interfaces

import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup

interface VideoSection : Section {
    fun update(group: VideoGroup)

    fun getPosition(): Int

    fun setPosition(index: Int)

    fun selectItem(item: Video?)
}
