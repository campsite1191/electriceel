package com.campsite1191.cove.media.youtubeapi.service.data

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemStoryboard
import com.campsite1191.cove.media.youtubeapi.formatbuilders.storyboard.YouTubeStoryParser
import com.campsite1191.cove.media.youtubeapi.formatbuilders.storyboard.YouTubeStoryParser.Storyboard

class YouTubeMediaItemStoryboard(storyboard: Storyboard) : MediaItemStoryboard {
    private val storyboardValue: Storyboard = storyboard
    private var size: Size? = null

    override val groupDurationMS: Int get() = storyboardValue.getGroupDurationMS()

    override val groupSize: Size get() {
        if (size == null) {
            size = Size(storyboardValue.getGroupSize())
        }
        return size!!
    }

    override fun getGroupUrl(imgNum: Int): String = storyboardValue.getGroupUrl(imgNum + size!!.startNum)

    class Size(private val size: YouTubeStoryParser.Size) : MediaItemStoryboard.Size {
        override val durationEachMS: Int get() = size.getDurationEachMS()

        override val startNum: Int get() = size.getStartNum()

        override val width: Int get() = size.getWidth()

        override val height: Int get() = size.getHeight()

        override val rowCount: Int get() = size.getRowCount()

        override val colCount: Int get() = size.getColCount()
    }

    companion object {
        fun from(storyboard: Storyboard?): MediaItemStoryboard? {
            if (storyboard == null) {
                return null
            }

            return YouTubeMediaItemStoryboard(storyboard)
        }
    }
}
