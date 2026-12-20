package com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui

import com.liskovsoft.mediaserviceinterfaces.data.EndScreenItem

/**
 * Where a card of the end screen goes on the screen: its place on the video's frame (fractions of it, see EndScreenItem) over the
 * frame as the player shows it (e.g. smaller than the screen next to a dialog, or letterboxed)
 */
object EndScreenPlacement {
    /**
     * @return left, top, right and bottom of the card, in the coordinates of the frame's
     */
    @JvmStatic
    fun place(item: EndScreenItem, frameLeft: Int, frameTop: Int, frameWidth: Int, frameHeight: Int): IntArray {
        val left = frameLeft + Math.round(item.getLeft() * frameWidth)
        val top = frameTop + Math.round(item.getTop() * frameHeight)
        val width = Math.round(item.getWidth() * frameWidth)
        val height = if (item.getAspectRatio() > 0) Math.round(width / item.getAspectRatio()) else 0

        return intArrayOf(left, top, left + width, top + height)
    }
}
