package com.campsite1191.cove.ui.mod.leanback.widget

import com.campsite1191.cove.playback.ui.actions.PlaybackAction

/**
 * Interface for receiving notification when a [PlaybackAction] is long clicked.
 */
fun interface OnActionLongClickedListener {
    /**
     * Callback fired when the host fragment receives an action.
     */
    fun onActionLongClicked(action: PlaybackAction): Boolean
}
