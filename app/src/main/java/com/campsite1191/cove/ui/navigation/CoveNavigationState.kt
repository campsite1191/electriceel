package com.campsite1191.cove.ui.navigation

import androidx.navigation.NavHostController

/**
 * Shared state between the single activity and its NavHost: the controller, the current
 * destination's key/back handle, and callbacks the activity forwards (new intents).
 */
class CoveNavigationState {
    var navController: NavHostController? = null
    var destinationHandle: DestinationHandle? = null
    var dialogHandle: DestinationHandle? = null
    var onNewIntentHandler: (() -> Unit)? = null

    fun updateHandle(handle: DestinationHandle?) {
        if (handle != null) {
            destinationHandle = handle
        } else if (destinationHandle == null) {
            destinationHandle = null
        }
    }

    fun clearHandle(handle: DestinationHandle) {
        if (destinationHandle === handle) {
            destinationHandle = null
        }
    }
}
