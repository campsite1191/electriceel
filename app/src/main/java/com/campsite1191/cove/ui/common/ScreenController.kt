package com.campsite1191.cove.ui.common

import android.app.Activity
import android.content.Context
import android.content.res.Resources
import android.os.Bundle
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.HostActivityView

/**
 * Lifecycle of a screen's controller, driven by its Compose destination.
 */
abstract class ScreenController(protected val hostContext: Context) : HostActivityView {
    protected val context: Context get() = hostContext
    protected val resources: Resources get() = hostContext.resources
    protected var isResumed: Boolean = false
        private set
    protected var isDestroyed: Boolean = false
        private set

    protected fun requireContext(): Context = hostContext
    protected fun getString(resId: Int): String = hostContext.getString(resId)
    override val hostActivity: Activity? get() = Utils.findActivity(hostContext)
    protected val activity: Activity? get() = hostActivity

    open fun onCreate(savedInstanceState: Bundle?) {}
    open fun onStart() {}
    open fun onResume() { isResumed = true }
    open fun onPause() { isResumed = false }
    open fun onStop() {}
    open fun onDestroy() { isDestroyed = true }
    open fun onSaveInstanceState(outState: Bundle) {}
}
