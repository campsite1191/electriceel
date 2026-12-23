package com.campsite1191.cove.ui.modern.common

import android.view.KeyEvent
import android.view.View

/**
 * The modern screens in a right-to-left language (Arabic, Persian, Hebrew) are mirrored, as the classic ones.
 */
object Rtl {
        fun isRtl(view: View): Boolean = view.layoutDirection == View.LAYOUT_DIRECTION_RTL

    /**
     * The key toward the start of the screen, the rail's side: Left, Right in a right-to-left language.
     */
        fun startKey(view: View): Int = if (isRtl(view)) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT

    /**
     * The key toward the end of the screen.
     */
        fun endKey(view: View): Int = if (isRtl(view)) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT

    /**
     * The focus search direction toward the start of the screen.
     */
        fun startFocus(view: View): Int = if (isRtl(view)) View.FOCUS_RIGHT else View.FOCUS_LEFT

    /**
     * A horizontal translation given toward the end (positive) or the start (negative), as an x offset.
     */
        fun towardEnd(view: View, shift: Float): Float = if (isRtl(view)) -shift else shift
}
