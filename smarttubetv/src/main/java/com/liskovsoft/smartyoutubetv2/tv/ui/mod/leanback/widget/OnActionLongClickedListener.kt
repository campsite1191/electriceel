package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.widget

import androidx.leanback.widget.Action

/**
 * Interface for receiving notification when an [Action] is long clicked.
 */
fun interface OnActionLongClickedListener {
    /**
     * Callback fired when the host fragment receives an action.
     */
    fun onActionLongClicked(action: Action): Boolean
}
