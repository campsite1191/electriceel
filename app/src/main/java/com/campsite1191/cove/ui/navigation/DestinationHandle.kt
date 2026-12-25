package com.campsite1191.cove.ui.navigation

import android.view.KeyEvent
import android.view.MotionEvent

/**
 * Key and back handling of the destination on screen, dispatched by the single activity before
 * Compose/Navigation handles the event.
 */
interface DestinationHandle {
    /** A D-pad/menu key down; false lets the focused Compose node or Navigation handle it. */
    fun onKeyDown(keyCode: Int): Boolean = false

    /** A raw key event (down and up) for screens that handle the full event. */
    fun onKeyEvent(event: KeyEvent): Boolean = false

    /** A touch event observed by the destination; false lets the normal dispatch continue. */
    fun onTouchEvent(event: MotionEvent): Boolean = false

    /** A generic motion event (gamepad triggers, scroll); false lets the normal dispatch continue. */
    fun onGenericMotionEvent(event: MotionEvent): Boolean = false

    /** Back; false lets the Navigation graph pop the destination. */
    fun onBackPressed(): Boolean = false
}
