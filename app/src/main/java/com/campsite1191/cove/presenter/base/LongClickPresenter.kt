package com.campsite1191.cove.presenter.base

import android.view.KeyEvent
import androidx.leanback.widget.Presenter
import com.campsite1191.cove.sharedutils.helpers.KeyHelpers
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GeneralData

abstract class LongClickPresenter : Presenter() {
    private var longPressedListener: OnItemLongPressedListener? = null
    private var longPressDisabled: Boolean? = null

    fun setOnItemViewLongPressedListener(listener: OnItemLongPressedListener?) {
        longPressedListener = listener
    }

    /**
     * Don't forget to call this method in descendants!
     */
    override fun onBindViewHolder(viewHolder: ViewHolder, item: Any?) {
        if (longPressDisabled == null) {
            longPressDisabled = GeneralData.instance(viewHolder.view.context).isOkButtonLongPressDisabled()
        }

        viewHolder.view.setOnLongClickListener {
            val listener = longPressedListener
            if (listener != null && longPressDisabled != true) {
                listener.onItemLongPressed(viewHolder, item)

                true // don't provoke single click event
            } else {
                false // work as usual
            }
        }

        viewHolder.view.setOnKeyListener { _, keyCode, event ->
            val listener = longPressedListener
            if (listener != null && KeyHelpers.isMenuKey(keyCode)) {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    listener.onItemLongPressed(viewHolder, item)
                }
            }

            false // enable navigation events
        }
    }

    override fun onUnbindViewHolder(viewHolder: ViewHolder) {
        if (longPressedListener != null) {
            viewHolder.view.setOnLongClickListener(null)
        }

        if (longPressedListener != null) {
            viewHolder.view.setOnKeyListener(null)
        }
    }
}
