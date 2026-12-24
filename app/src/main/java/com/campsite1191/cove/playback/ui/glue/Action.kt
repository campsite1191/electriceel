package com.campsite1191.cove.playback.ui.glue

import android.graphics.drawable.Drawable

/**
 * One action of the controls row: an id, an icon, two label lines and the key codes that
 * invoke it.
 */
open class Action(val id: Int) {
    var icon: Drawable? = null
    var label1: CharSequence? = null
    var label2: CharSequence? = null
    private val keyCodes = ArrayList<Int>()

    fun addKeyCode(keyCode: Int) {
        keyCodes.add(keyCode)
    }

    fun removeKeyCode(keyCode: Int) {
        keyCodes.remove(keyCode)
    }

    fun respondsToKeyCode(keyCode: Int): Boolean = keyCodes.contains(keyCode)
}
