package com.liskovsoft.youtubeapi.formatbuilders.mpdbuilder

import com.liskovsoft.mediaserviceinterfaces.data.MediaFormat
import com.liskovsoft.sharedutils.helpers.Helpers

class MediaFormatComparator @JvmOverloads constructor(
    private var mOrderType: Int = ORDER_DESCENDANT
) : Comparator<MediaFormat> {
    companion object {
        const val ORDER_DESCENDANT = 0
        const val ORDER_ASCENDANT = 1
    }

    /**
     * NOTE: Descendant sorting (better on top). High quality playback on external player.
     */
    override fun compare(left: MediaFormat, right: MediaFormat): Int {
        var leftItem = left
        var rightItem = right

        if (leftItem.getGlobalSegmentList() != null ||
            rightItem.getGlobalSegmentList() != null
        ) {
            return 1
        }

        if (mOrderType == ORDER_ASCENDANT) {
            val tmpItem = leftItem
            leftItem = rightItem
            rightItem = tmpItem
        }

        val leftItemBitrate = parseInt(leftItem.getBitrate())
        val rightItemBitrate = parseInt(rightItem.getBitrate())

        val leftItemHeight = leftItem.getHeight()
        val rightItemHeight = rightItem.getHeight()

        var delta = rightItemHeight - leftItemHeight

        if (delta == 0) {
            delta = rightItemBitrate - leftItemBitrate
        }

        return delta
    }

    private fun parseInt(num: String?): Int {
        if (!Helpers.isNumeric(num)) {
            return 0
        }

        return num!!.toInt()
    }
}
