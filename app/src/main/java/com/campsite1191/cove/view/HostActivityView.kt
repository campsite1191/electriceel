package com.campsite1191.cove.view

import android.app.Activity

/**
 * A presenter view backed by a Compose destination or controller rather than a View/Fragment:
 * lets the presenter resolve the hosting Activity (and its lifecycle) as it did before.
 */
interface HostActivityView {
    fun getHostActivity(): Activity?
}
