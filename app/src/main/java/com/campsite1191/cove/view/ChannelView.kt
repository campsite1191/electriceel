package com.campsite1191.cove.view

import com.campsite1191.cove.model.VideoGroup

interface ChannelView {
    fun update(videoGroup: VideoGroup)
    fun updatePosition(index: Int)
    fun showProgressBar(show: Boolean)
    fun clear()
}
