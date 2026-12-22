package com.campsite1191.cove.playback.ui.actions

import androidx.leanback.widget.PlaybackControlsRow

/**
 * Bridge for the classic player only: its Leanback controls row holds [androidx.leanback.widget.Action]s,
 * while the player's actions are app-owned [PlaybackAction]s. This exposes one as the Leanback
 * MultiAction the row (and its presenters) expect, mirroring its icon, labels and state index.
 *
 * The modern player does not use this: it reads the [delegate] directly.
 */
class LeanbackPlaybackAction(val delegate: PlaybackAction) :
    PlaybackControlsRow.MultiAction(delegate.id) {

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
