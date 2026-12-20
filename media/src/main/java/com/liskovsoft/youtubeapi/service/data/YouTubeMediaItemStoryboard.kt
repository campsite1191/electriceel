package com.liskovsoft.youtubeapi.service.data

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemStoryboard
import com.liskovsoft.youtubeapi.formatbuilders.storyboard.YouTubeStoryParser
import com.liskovsoft.youtubeapi.formatbuilders.storyboard.YouTubeStoryParser.Storyboard

class YouTubeMediaItemStoryboard(storyboard: Storyboard) : MediaItemStoryboard {
    private val mStoryboard: Storyboard = storyboard
    private var mSize: Size? = null

    override fun getGroupDurationMS(): Int = mStoryboard.getGroupDurationMS()

    override fun getGroupSize(): Size {
        if (mSize == null) {
            mSize = Size(mStoryboard.getGroupSize())
        }
        return mSize!!
    }

    override fun getGroupUrl(imgNum: Int): String {
        return mStoryboard.getGroupUrl(imgNum + mSize!!.getStartNum())
    }

    class Size(private val mSize: YouTubeStoryParser.Size) : MediaItemStoryboard.Size {
        override fun getDurationEachMS(): Int = mSize.getDurationEachMS()

        override fun getStartNum(): Int = mSize.getStartNum()

        override fun getWidth(): Int = mSize.getWidth()

        override fun getHeight(): Int = mSize.getHeight()

        override fun getRowCount(): Int = mSize.getRowCount()

        override fun getColCount(): Int = mSize.getColCount()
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
