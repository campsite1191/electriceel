package com.campsite1191.cove.playback.ui.actions

import com.campsite1191.cove.playback.ui.glue.PlaybackControlsRow

/**
 * Bridge between the Leanback controls row and the app-owned actions: the row holds
 * [com.campsite1191.cove.playback.ui.glue.Action]s, while the player's actions are [PlaybackAction]s. This
 * exposes one as the Leanback MultiAction the row expects, mirroring its icon, labels and state
 * index (and taking the row's index changes back into the [delegate]).
 *
 * The Compose pills read the [delegate] directly; their clicks and long clicks go through this
 * bridge only to share one dispatch path with the row's own actions and keys.
 */
class LeanbackPlaybackAction(val delegate: PlaybackAction) : PlaybackControlsRow.MultiAction(delegate.id) {
    init {
        sync()
    }

    /** Copies the delegate's current icon and labels into the row action. */
    fun sync() {
        icon = delegate.icon
        label1 = delegate.label1
        label2 = delegate.label2
        index = delegate.getIndex()
    }
}
