package com.liskovsoft.smartyoutubetv2.tv.presenter

import android.os.Handler
import android.os.Looper
import android.view.View
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.complexcardview.ComplexImageCardView
import java.util.ArrayList
import java.util.HashMap
import java.util.HashSet

/**
 * Keeps the cards bound together (the first screen of a grid or of the rows, a row scrolling in) hidden till all their images are in,
 * so they show complete at once rather than with the images popping in. No time limit: a slow image keeps its cards hidden
 * till it's in, or failed for good (Glide's timeouts, then the placeholder).<br></br>
 * A held card keeps its place and its focus (see ComplexImageCardView.setContentHidden). The title of a row bound with its cards
 * shows with them (see [holdWith]).<br></br>
 * One hold is shared by the presenters of a view (e.g. of the videos, the shorts and the rows), so all it binds together shows together.
 */
class CardHold {
    private val handler = Handler(Looper.getMainLooper())
    private val batchByView = HashMap<View, Batch>()
    // The views bound in this pass (e.g. a layout) join it
    private var openBatch: Batch? = null
    // The batches not shown yet, the open one too (see runWhenShown)
    private var unshownBatches = 0
    private val onShown = ArrayList<Runnable>()
    private val closeBatch = Runnable {
        val batch = openBatch
        openBatch = null

        batch?.close()
    }

    /**
     * Hides the card till its image is in (see [ready]). A card other than the classic one is made transparent, so it
     * keeps its place and its focus.
     */
    fun hold(card: View) {
        drop(card) // bound again before its image came in

        getOpenBatch().add(card, true)
    }

    /**
     * Hides the view (e.g. the title of a row) with the cards bound with it, till they're in. When none of them is held,
     * it isn't hidden, not even till the batch closes. Transparent rather than invisible, so it keeps its place.
     */
    fun holdWith(view: View) {
        drop(view) // bound again before the cards came in

        getOpenBatch().add(view, false)
    }

    /**
     * The image of the card is in, or failed for good
     */
    fun ready(card: View) {
        batchByView[card]?.ready(card)
    }

    /**
     * Shows the view at once, e.g. it's unbound
     */
    fun drop(view: View) {
        val batch = batchByView.remove(view)

        if (batch != null) {
            show(view)
            batch.ready(view)
        }
    }

    /**
     * Runs the action once every card bound so far shows, at once when none is held. The cards bound in this pass (e.g. the layout
     * that just ran) count: their batch closes after it. E.g. a page that shows with its first cards.
     */
    fun runWhenShown(action: Runnable) {
        if (unshownBatches == 0) {
            action.run()
        } else {
            onShown.add(action)
        }
    }

    private fun getOpenBatch(): Batch {
        var batch = openBatch

        if (batch == null) {
            batch = Batch()
            openBatch = batch
            unshownBatches++
            handler.post(closeBatch)
        }

        return batch
    }

    private fun onBatchShown() {
        unshownBatches--

        if (unshownBatches == 0 && onShown.isNotEmpty()) {
            val actions = ArrayList(onShown)
            onShown.clear()

            for (action in actions) {
                action.run()
            }
        }
    }

    private inner class Batch {
        private val views = ArrayList<View>()
        private val pending = HashSet<View>()
        private var closed = false
        // A card is held: the views of the batch are hidden
        private var isHidden = false
        private var isShown = false

        /**
         * @param isPending the batch shows when it's ready (a card), rather than with the others (the title of a row)
         */
        fun add(view: View, isPending: Boolean) {
            views.add(view)
            batchByView[view] = this

            if (isPending) {
                pending.add(view)
            }

            if (isHidden) {
                hide(view)
            } else if (isPending) {
                // The first card: the views bound before it hide with it
                isHidden = true

                for (added in views) {
                    if (batchByView[added] === this) {
                        hide(added)
                    }
                }
            }
        }

        fun ready(view: View) {
            pending.remove(view)
            revealIfDone()
        }

        fun close() {
            closed = true
            revealIfDone()
        }

        private fun revealIfDone() {
            if (closed && pending.isEmpty()) {
                reveal()
            }
        }

        private fun reveal() {
            if (isShown) {
                return
            }

            isShown = true

            for (view in views) {
                if (batchByView[view] === this) {
                    batchByView.remove(view)
                    show(view)
                }
            }

            views.clear()
            onBatchShown()
        }
    }

    private companion object {
        private fun hide(view: View) {
            if (view is ComplexImageCardView) {
                view.setContentHidden(true)
            } else {
                view.alpha = 0f
            }
        }

        private fun show(view: View) {
            if (view is ComplexImageCardView) {
                view.setContentHidden(false)
            } else {
                view.alpha = 1f
            }
        }
    }
}
