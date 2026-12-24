package com.campsite1191.cove.ui.dialogs

import android.content.Context
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout

/**
 * Root view of a dialog panel: Back closes the top list of the panel's fragment stack before it closes the dialog (see
 * [DialogPanelFragment]).
 */
class DialogPanelRootView : FrameLayout {
    var onBackKeyListener: View.OnKeyListener? = null

    constructor(context: Context) : super(context)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        var handled = false

        if (event.action == KeyEvent.ACTION_UP && event.keyCode == KeyEvent.KEYCODE_BACK) {
            val listener = onBackKeyListener

            if (listener != null) {
                handled = listener.onKey(this, event.keyCode, event)
            }
        }

        return handled || super.dispatchKeyEvent(event)
    }
}
