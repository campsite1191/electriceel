package com.campsite1191.cove.ui.mod.leanback.headers

import android.view.KeyEvent
import android.view.View
import android.view.View.OnLayoutChangeListener
import androidx.leanback.app.HeadersSupportFragment
import androidx.leanback.widget.ItemBridgeAdapter
import androidx.leanback.widget.Row
import androidx.leanback.widget.RowHeaderPresenter
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.KeyHelpers

class ExtendedHeadersSupportFragment : HeadersSupportFragment() {
    fun interface OnHeaderLongPressedListener {
        /**
         * Called when a header item has been long pressed.
         *
         * @param viewHolder Row ViewHolder object corresponding to the selected Header.
         * @param row Row object corresponding to the selected Header.
         */
        fun onHeaderLongPressed(viewHolder: RowHeaderPresenter.ViewHolder, row: Row)
    }

    private var onHeaderLongPressedListener: OnHeaderLongPressedListener? = null

    private val customAdapterListener: ItemBridgeAdapter.AdapterListener =
        object : ItemBridgeAdapter.AdapterListener() {
            override fun onCreate(viewHolder: ItemBridgeAdapter.ViewHolder) {
                val wrapper = Helpers.getField(this@ExtendedHeadersSupportFragment, "mWrapper") as ItemBridgeAdapter.Wrapper?
                val layoutChangeListener = Helpers.getField(this@ExtendedHeadersSupportFragment, "sLayoutChangeListener") as OnLayoutChangeListener?

                val headerView: View = viewHolder.viewHolder.view
                headerView.setOnClickListener {
                    val listener = Helpers.getField(this@ExtendedHeadersSupportFragment, "mOnHeaderClickedListener") as OnHeaderClickedListener?
                    listener?.onHeaderClicked(viewHolder.viewHolder as RowHeaderPresenter.ViewHolder, viewHolder.item as Row)
                }

                // NEW CODE
                headerView.setOnLongClickListener {
                    val listener = onHeaderLongPressedListener
                    if (listener != null) {
                        listener.onHeaderLongPressed(viewHolder.viewHolder as RowHeaderPresenter.ViewHolder, viewHolder.item as Row)
                        true // don't provoke single click event
                    } else {
                        false // work as usual
                    }
                }

                // NEW CODE
                headerView.setOnKeyListener { _, keyCode, event ->
                    val listener = onHeaderLongPressedListener
                    if (listener != null && KeyHelpers.isMenuKey(keyCode)) {
                        if (event.action == KeyEvent.ACTION_DOWN) {
                            listener.onHeaderLongPressed(viewHolder.viewHolder as RowHeaderPresenter.ViewHolder, viewHolder.item as Row)
                        }
                    }

                    false // enable navigation events
                }

                if (wrapper != null) {
                    viewHolder.itemView.addOnLayoutChangeListener(layoutChangeListener)
                } else {
                    headerView.addOnLayoutChangeListener(layoutChangeListener)
                }
            }
        }

    init {
        Helpers.setField(this, "mAdapterListener", customAdapterListener)
    }

    fun setOnHeaderLongPressedListener(listener: OnHeaderLongPressedListener?) {
        onHeaderLongPressedListener = listener
    }
}
