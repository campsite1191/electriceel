package com.campsite1191.cove.ui.navigation

/**
 * Key and back handling of the destination on screen, dispatched by the single activity before
 * Compose/Navigation handles the event.
 */
interface DestinationHandle {
    /** A D-pad/menu key down; false lets the focused Compose node or Navigation handle it. */
    fun onKeyDown(keyCode: Int): Boolean = false

    /** Back; false lets the Navigation graph pop the destination. */
    fun onBackPressed(): Boolean = false
}
