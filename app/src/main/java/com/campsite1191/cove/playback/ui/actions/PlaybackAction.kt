package com.campsite1191.cove.playback.ui.actions

import android.graphics.drawable.Drawable

/**
 * The player's action model, owned by the app instead of Leanback: an id, the icon and labels
 * shown, its group in the modern transport, whether it is enabled, its state index (for the
 * actions that cycle through states) and what a click or a long click does.
 *
 * The classic player still feeds a Leanback controls row, which takes Leanback Actions: see
 * [LeanbackPlaybackAction], the bridge that exposes one of these to it. The modern player uses
 * these directly.
 */
open class PlaybackAction(val id: Int) {
    var icon: Drawable? = null
    var label1: CharSequence? = null
    var label2: CharSequence? = null

    /** The modern transport group (see ActionStyle), set when the modern controls are built. */
    var group: Int = -1

    var enabled: Boolean = true

    /** What a click does, when the glue handles it. */
    var onClick: ((PlaybackAction) -> Boolean)? = null

    /** What a long click does, when the glue handles it. */
    var onLongClick: ((PlaybackAction) -> Boolean)? = null

    private var index = 0
    private var drawables: Array<Drawable?>? = null
    private var labels: Array<CharSequence?>? = null
    private var secondaryLabels: Array<CharSequence?>? = null

    /**
     * Sets the state index and shows that state's drawable and labels (as Leanback's MultiAction).
     */
    open fun updateIndex(index: Int) {
        this.index = index
        drawables?.let { icon = it.getOrNull(index) }
        labels?.let { label1 = it.getOrNull(index) }
        secondaryLabels?.let { label2 = it.getOrNull(index) }
    }

    val indexProp: Int get() = index

    fun updateDrawables(drawables: Array<Drawable?>) {
        this.drawables = drawables
        updateIndex(0)
    }

    fun updateLabels(labels: Array<out CharSequence?>) {
        this.labels = Array(labels.size) { labels[it] }
        updateIndex(0)
    }

    fun updateSecondaryLabels(labels: Array<out CharSequence?>) {
        this.secondaryLabels = Array(labels.size) { labels[it] }
        updateIndex(0)
    }

    fun nextIndex() {
        val count = actionCount
        if (count > 0) {
            updateIndex((index + 1) % count)
        }
    }

    val actionCount: Int get() = drawables?.size ?: labels?.size ?: 0

    fun getDrawable(index: Int): Drawable? = drawables?.getOrNull(index)

    fun getLabel(index: Int): CharSequence? = labels?.getOrNull(index)

    fun getSecondaryLabel(index: Int): CharSequence? = secondaryLabels?.getOrNull(index)
}
