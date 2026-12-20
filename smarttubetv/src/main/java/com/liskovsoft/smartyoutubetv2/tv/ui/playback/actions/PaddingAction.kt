package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions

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
