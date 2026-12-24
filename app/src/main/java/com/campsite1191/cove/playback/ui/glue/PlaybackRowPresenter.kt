package com.campsite1191.cove.playback.ui.glue

import android.view.View
import android.view.ViewGroup

/**
 * Renders the player's controls row: creates its view, binds the row to it and lets the
 * host know when the row is selected or reappears.
 */
abstract class PlaybackRowPresenter {
    /**
     * Holder of a row's view.
     */
    open class ViewHolder(val view: View) {
        var row: PlaybackControlsRow? = null
        var isSelected: Boolean = false
        var onKeyListener: View.OnKeyListener? = null
        var onItemClicked: ((Action) -> Unit)? = null
    }

    abstract fun createRowViewHolder(parent: ViewGroup): ViewHolder

    open fun onBindRowViewHolder(holder: ViewHolder, item: Any) {
        holder.row = item as? PlaybackControlsRow
    }

    open fun onUnbindRowViewHolder(holder: ViewHolder) {
        holder.row = null
    }

    open fun onRowViewSelected(holder: ViewHolder, selected: Boolean) {
        holder.isSelected = selected
    }

    open fun onRowViewAttachedToWindow(holder: ViewHolder) {
    }

    open fun onRowViewDetachedFromWindow(holder: ViewHolder) {
    }

    open fun onReappear(holder: ViewHolder) {
    }
}
