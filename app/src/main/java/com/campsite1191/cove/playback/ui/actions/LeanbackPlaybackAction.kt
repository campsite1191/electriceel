package com.campsite1191.cove.playback.ui.actions

import androidx.core.content.res.getDrawableOrThrow
import androidx.leanback.widget.PlaybackControlsRow

/**
 * Bridge between the Leanback controls row and the app-owned actions: the row holds
 * [androidx.leanback.widget.Action]s, while the player's actions are [PlaybackAction]s. This
 * exposes one as the Leanback MultiAction the row expects, mirroring its icon, labels and state
 * index (and taking the row's index changes back into the [delegate]).
 *
 * The Compose pills read the [delegate] directly; their clicks and long clicks go through this
 * bridge only to share one dispatch path with the row's own actions and keys.
 */
class LeanbackPlaybackAction(val delegate: PlaybackAction) : PlaybackControlsRow.MultiAction(delegate.id) {

    private var syncing = false

    init {
        sync()
    }

    /** Copies the delegate's current icon, labels and index into the Leanback action. */
    fun sync() {
        syncing = true
        try {
            val count = delegate.getActionCount()
            if (count > 0) {
                setDrawables(Array(count) { delegate.getDrawable(it) })
                setLabels(Array(count) { delegate.getLabel(it)?.toString() })
                if ((0 until count).any { delegate.getSecondaryLabel(it) != null }) {
                    setSecondaryLabels(Array(count) { delegate.getSecondaryLabel(it)?.toString() })
                }
                super.setIndex(delegate.getIndex())
            } else {
                setIcon(delegate.icon)
                setLabel1(delegate.label1)
                setLabel2(delegate.label2)
            }
        } finally {
            syncing = false
        }
    }

    override fun setIndex(index: Int) {
        super.setIndex(index)
        // The row changes the state: the app-owned action follows it
        if (!syncing && delegate.getIndex() != index) {
            delegate.setIndex(index)
        }
    }
}
