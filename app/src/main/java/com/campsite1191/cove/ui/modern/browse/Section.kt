package com.campsite1191.cove.ui.modern.browse

import android.view.View
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup

/**
 * Content of the selected section (rows or grid).
 */
interface Section {
    val view: View
    fun update(group: VideoGroup?)
    fun clear()
    fun isEmpty(): Boolean
    val positionValue: Int
    fun updatePosition(index: Int)
    fun selectItem(item: Video?)
    fun focusContent(): Boolean

    /**
     * A section that shows the loading state itself (e.g. only over a part of the page).
     */
    interface LoadingHost {
        fun showLoading(show: Boolean)
    }
}
