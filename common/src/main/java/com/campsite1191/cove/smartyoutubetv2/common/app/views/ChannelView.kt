package com.campsite1191.cove.smartyoutubetv2.common.app.views

import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup

interface ChannelView {
    fun update(videoGroup: VideoGroup)
    fun setPosition(index: Int)
    fun showProgressBar(show: Boolean)
    fun clear()
}
