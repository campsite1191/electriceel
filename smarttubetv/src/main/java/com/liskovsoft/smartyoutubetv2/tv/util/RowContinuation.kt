package com.liskovsoft.smartyoutubetv2.tv.util

import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter
import java.util.WeakHashMap

/**
 * Tells when a row needs its next page. Moving right, it's loaded well before the end, so it's pulled and filtered
 * while there are still cards to show. At the end it's asked for on each card, as before (e.g. after a failed load).
 */
class RowContinuation {
    companion object {
        const val NONE = 0
        const val NEAR_END = 1
        const val END = 2
    }

    // Row -> its last card when its next page was asked for near the end. Once per page.
    private val askedNearEnd = WeakHashMap<VideoGroupObjectAdapter, Any?>()
    private var selectedRow: VideoGroupObjectAdapter? = null
    private var selectedIndex = -1

    /**
     * @param index the index of the selected card in the row
     * @return NONE, NEAR_END to load the next page before it's needed or END
     */
    fun onItemSelected(row: VideoGroupObjectAdapter, index: Int): Int {
        val isMovingRight = row === selectedRow && index > selectedIndex
        selectedRow = row
        selectedIndex = index

        val size = row.size()

        if (index > size - ViewUtil.ROW_SCROLL_CONTINUE_NUM) {
            return END
        }

        val last = row.get(size - 1)

        if (isMovingRight && index > size - ViewUtil.ROW_PRELOAD_NUM && askedNearEnd[row] !== last) {
            askedNearEnd[row] = last
            return NEAR_END
        }

        return NONE
    }
}
