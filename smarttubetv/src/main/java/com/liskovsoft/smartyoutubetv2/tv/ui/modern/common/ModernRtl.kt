package com.liskovsoft.smartyoutubetv2.tv.ui.modern.common

import android.view.KeyEvent
import android.view.View

/**
 * The modern screens in a right-to-left language (Arabic, Persian, Hebrew) are mirrored, as the classic ones.
 */
object ModernRtl {
    @JvmStatic
    fun isRtl(view: View): Boolean = view.layoutDirection == View.LAYOUT_DIRECTION_RTL

    /**
     * The key toward the start of the screen, the rail's side: Left, Right in a right-to-left language.
     */
    @JvmStatic
    fun startKey(view: View): Int = if (isRtl(view)) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT

    /**
     * The key toward the end of the screen.
     */
    @JvmStatic
    fun endKey(view: View): Int = if (isRtl(view)) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT

    /**
     * The focus search direction toward the start of the screen.
     */
    @JvmStatic
    fun startFocus(view: View): Int = if (isRtl(view)) View.FOCUS_RIGHT else View.FOCUS_LEFT

    /**
     * A horizontal translation given toward the end (positive) or the start (negative), as an x offset.
     */
    @JvmStatic
    fun towardEnd(view: View, shift: Float): Float = if (isRtl(view)) -shift else shift
}
