package com.campsite1191.cove.ui.browse

import androidx.compose.runtime.Composable
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup

/**
 * Content of the selected section (rows or grid) in pure Jetpack Compose.
 */
interface Section {
    @Composable
    fun Content()

    fun update(group: VideoGroup?)
    fun clear()
    fun isEmpty(): Boolean
    val positionValue: Int
    fun updatePosition(index: Int)
    fun selectItem(item: Video?)
    fun focusContent(): Boolean
    fun isAtStartEdge(): Boolean = true
    fun isAtTopEdge(): Boolean = false
    fun dispose() = Unit

    /**
     * A section that shows the loading state itself (e.g. only over a part of the page).
     */
    interface LoadingHost {
        fun showLoading(show: Boolean)
    }
}
