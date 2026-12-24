package com.campsite1191.cove.playback.ui.host

import android.content.Context
import android.util.AttributeSet
import android.view.KeyEvent
import android.widget.FrameLayout

/**
 * Root of the player host: lets the host see key events before the content views do
 * (the player glue's keys and the controls overlay's show/hide on keys).
 */
class PlayerHostLayout(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {
    var keyInterceptor: ((KeyEvent) -> Boolean)? = null

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (keyInterceptor?.invoke(event) == true) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}
