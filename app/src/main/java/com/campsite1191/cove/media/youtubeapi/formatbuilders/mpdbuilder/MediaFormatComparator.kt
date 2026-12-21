package com.campsite1191.cove.media.youtubeapi.formatbuilders.mpdbuilder

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.sharedutils.helpers.Helpers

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

        if (leftItem.globalSegmentList != null ||
            rightItem.globalSegmentList != null
        ) {
            return 1
        }

        if (mOrderType == ORDER_ASCENDANT) {
            val tmpItem = leftItem
            leftItem = rightItem
            rightItem = tmpItem
        }

        val leftItemBitrate = parseInt(leftItem.bitrate)
        val rightItemBitrate = parseInt(rightItem.bitrate)

        val leftItemHeight = leftItem.height
        val rightItemHeight = rightItem.height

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
