package com.campsite1191.cove.media.youtubeapi.service.data

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemStoryboard
import com.campsite1191.cove.media.youtubeapi.formatbuilders.storyboard.YouTubeStoryParser
import com.campsite1191.cove.media.youtubeapi.formatbuilders.storyboard.YouTubeStoryParser.Storyboard

class YouTubeMediaItemStoryboard(storyboard: Storyboard) : MediaItemStoryboard {
    private val storyboardValue: Storyboard = storyboard
    private var size: Size? = null

    override val groupDurationMS: Int get() = storyboardValue.groupDurationMS

    override val groupSize: Size get() {
        if (size == null) {
            size = Size(storyboardValue.groupSize)
        }
        return requireNotNull(size)
    }

    override fun getGroupUrl(imgNum: Int): String = storyboardValue.getGroupUrl(imgNum + requireNotNull(size).startNum)

    class Size(private val size: YouTubeStoryParser.Size) : MediaItemStoryboard.Size {
        override val durationEachMS: Int get() = size.durationEachMS

        override val startNum: Int get() = size.startNum

        override val width: Int get() = size.widthProp

        override val height: Int get() = size.heightProp

        override val rowCount: Int get() = size.rowCount

        override val colCount: Int get() = size.colCount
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
