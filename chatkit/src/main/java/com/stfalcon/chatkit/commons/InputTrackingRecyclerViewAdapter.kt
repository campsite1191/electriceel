package com.stfalcon.chatkit.commons

import android.view.KeyEvent
import android.view.View
import androidx.recyclerview.widget.RecyclerView

/**
 * Created by vektor on 31/05/16.
 */
abstract class InputTrackingRecyclerViewAdapter<VH : RecyclerView.ViewHolder> : RecyclerView.Adapter<VH>() {

    var selectedItem: Int = 0

    private var attachedRecyclerView: RecyclerView? = null

    val recyclerView: RecyclerView?
        get() = attachedRecyclerView

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)

        attachedRecyclerView = recyclerView
        // Handle key up and key down and attempt to move selection
        recyclerView.setOnKeyListener { _, keyCode, event ->
            // Return false if scrolled to the bounds and allow focus to move off the list
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (isConfirmButton(event)) {
                    if ((event.flags and KeyEvent.FLAG_LONG_PRESS) == KeyEvent.FLAG_LONG_PRESS) {
                        attachedRecyclerView?.findViewHolderForAdapterPosition(selectedItem)?.itemView?.performLongClick()
                    } else {
                        event.startTracking()
                    }
                    true
                } else {
                    when (keyCode) {
                        KeyEvent.KEYCODE_DPAD_DOWN -> tryMoveSelection(1)
                        KeyEvent.KEYCODE_DPAD_UP -> tryMoveSelection(-1)
                        else -> false
                    }
                }
            } else if (event.action == KeyEvent.ACTION_UP && isConfirmButton(event) &&
                (event.flags and KeyEvent.FLAG_LONG_PRESS) != KeyEvent.FLAG_LONG_PRESS
            ) {
                attachedRecyclerView?.findViewHolderForAdapterPosition(selectedItem)?.itemView?.performClick()
                true
            } else {
                false
            }
        }
    }

    private fun tryMoveSelection(direction: Int): Boolean {
        val nextSelectItem = selectedItem + direction

        // If still within valid bounds, move the selection, notify to redraw, and scroll
        if (nextSelectItem >= 0 && nextSelectItem < itemCount) {
            notifyItemChanged(selectedItem)
            selectedItem = nextSelectItem
            notifyItemChanged(selectedItem)
            attachedRecyclerView?.smoothScrollToPosition(selectedItem)
            return true
        }

        return false
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        onBindViewHolder(holder, position)
    }

    companion object {
        @JvmStatic
        fun isConfirmButton(event: KeyEvent): Boolean {
            return when (event.keyCode) {
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_BUTTON_A -> true
                else -> false
            }
        }
    }
}
