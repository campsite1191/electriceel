package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui

import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem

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
        val left = frameLeft + Math.round(item.left * frameWidth)
        val top = frameTop + Math.round(item.top * frameHeight)
        val width = Math.round(item.width * frameWidth)
        val height = if (item.aspectRatio > 0) Math.round(width / item.aspectRatio) else 0

        return intArrayOf(left, top, left + width, top + height)
    }
}
