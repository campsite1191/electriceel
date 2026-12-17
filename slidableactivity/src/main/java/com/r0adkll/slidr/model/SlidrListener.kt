package com.r0adkll.slidr.model

import androidx.customview.widget.ViewDragHelper

/**
 * This listener interface is for receiving events from the sliding panel such as state changes
 * and slide progress
 */
interface SlidrListener {

    /**
     * This is called when the [ViewDragHelper] calls its
     * state change callback.
     *
     * @see ViewDragHelper.STATE_IDLE
     * @see ViewDragHelper.STATE_DRAGGING
     * @see ViewDragHelper.STATE_SETTLING
     *
     * @param state the [ViewDragHelper] state
     */
    fun onSlideStateChanged(state: Int)

    fun onSlideChange(percent: Float)

    fun onSlideOpened()

    /**
     * @return `true` than event was processed in the callback.
     */
    fun onSlideClosed(): Boolean
}
