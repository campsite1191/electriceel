package com.campsite1191.cove.playback.ui.actions

import androidx.leanback.widget.Action

/**
 * An action for displaying smaller icon.
 */
open class PaddingAction(id: Long) : Action(id) {
    /**
     * Padding in px
     */
    var padding: Int = 0
}
