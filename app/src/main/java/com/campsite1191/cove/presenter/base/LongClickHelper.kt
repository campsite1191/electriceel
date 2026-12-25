package com.campsite1191.cove.presenter.base

import android.view.KeyEvent
import android.view.View
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.util.helpers.KeyHelpers

/**
 * Handles the long press of a card's view and its MENU key, without a Leanback presenter:
 * the presenters using it extend their own Leanback base.
 */
class LongClickHelper {
    private var longPressedListener: OnItemLongPressedListener? = null
    private var longPressDisabled: Boolean? = null

    fun updateOnItemViewLongPressedListener(listener: OnItemLongPressedListener?) {
        longPressedListener = listener
    }

    fun bindLongClicks(view: View, item: Any?) {
        if (longPressDisabled == null) {
            longPressDisabled = GeneralDataEntryPoint.from(view.context).isOkButtonLongPressDisabled
        }

        view.setOnLongClickListener {
            val listener = longPressedListener
            if (listener != null && longPressDisabled != true) {
                listener.onItemLongPressed(view, item)

                true // don't provoke single click event
            } else {
                false // work as usual
            }
        }

        view.setOnKeyListener { _, keyCode, event ->
            val listener = longPressedListener
            if (listener != null && KeyHelpers.isMenuKey(keyCode)) {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    listener.onItemLongPressed(view, item)
                }
            }

            false // enable navigation events
        }
    }

    fun unbindLongClicks(view: View) {
        if (longPressedListener != null) {
            view.setOnLongClickListener(null)
            view.setOnKeyListener(null)
        }
    }
}

/**
 * A presenter that takes the long press listener of the cards it binds (see [LongClickHelper]).
 */
interface LongClickable {
    fun updateOnItemViewLongPressedListener(listener: OnItemLongPressedListener?)
}
