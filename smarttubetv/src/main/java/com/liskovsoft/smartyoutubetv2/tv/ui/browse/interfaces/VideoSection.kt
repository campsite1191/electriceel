package com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup

interface VideoSection : Section {
    fun update(group: VideoGroup)

    fun getPosition(): Int

    fun setPosition(index: Int)

    fun selectItem(item: Video?)
}
