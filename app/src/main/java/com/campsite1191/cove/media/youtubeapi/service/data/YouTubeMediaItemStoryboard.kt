package com.campsite1191.cove.media.youtubeapi.service.data

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemStoryboard
import com.campsite1191.cove.media.youtubeapi.formatbuilders.storyboard.YouTubeStoryParser
import com.campsite1191.cove.media.youtubeapi.formatbuilders.storyboard.YouTubeStoryParser.Storyboard

class YouTubeMediaItemStoryboard(storyboard: Storyboard) : MediaItemStoryboard {
    private val mStoryboard: Storyboard = storyboard
    private var mSize: Size? = null

    override val groupDurationMS: Int get() = mStoryboard.getGroupDurationMS()

    override val groupSize: Size get() {
        if (mSize == null) {
            mSize = Size(mStoryboard.getGroupSize())
        }
        return mSize!!
    }

    override fun getGroupUrl(imgNum: Int): String {
        return mStoryboard.getGroupUrl(imgNum + mSize!!.startNum)
    }

    class Size(private val mSize: YouTubeStoryParser.Size) : MediaItemStoryboard.Size {
        override val durationEachMS: Int get() = mSize.getDurationEachMS()

        override val startNum: Int get() = mSize.getStartNum()

        override val width: Int get() = mSize.getWidth()

        override val height: Int get() = mSize.getHeight()

        override val rowCount: Int get() = mSize.getRowCount()

        override val colCount: Int get() = mSize.getColCount()
    }

    companion object {
        @JvmStatic
        fun from(storyboard: Storyboard?): MediaItemStoryboard? {
            if (storyboard == null) {
                return null
            }

            return YouTubeMediaItemStoryboard(storyboard)
        }
    }
}
