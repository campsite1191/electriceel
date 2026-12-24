package com.campsite1191.cove.ui.common

import android.app.Activity
import android.content.Context
import android.content.res.Resources
import android.os.Bundle
import android.view.View
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.HostActivityView

/**
 * Lifecycle of a screen's controller, driven by its Compose destination instead of a Fragment: the
 * controller owns its root view and receives the same lifecycle calls a Fragment used to.
 */
abstract class ScreenController(protected val hostContext: Context) : HostActivityView {
    protected val context: Context get() = hostContext
    protected val resources: Resources get() = hostContext.resources
    protected var isResumed: Boolean = false
        private set
    protected var isDestroyed: Boolean = false
        private set
    protected var rootView: View? = null
    protected val view: View? get() = rootView

    protected fun requireContext(): Context = hostContext
    protected fun getString(resId: Int): String = hostContext.getString(resId)
    override fun getHostActivity(): Activity? = Utils.findActivity(hostContext)
    protected fun getActivity(): Activity? = Utils.findActivity(hostContext)

    open fun onCreate(savedInstanceState: Bundle?) {}
    open fun onActivityCreated(savedInstanceState: Bundle?) {}
    open fun onCreateView(savedInstanceState: Bundle?): View? = null
    open fun onViewCreated(view: View, savedInstanceState: Bundle?) {}
    open fun onStart() {}
    open fun onResume() { isResumed = true }
    open fun onPause() { isResumed = false }
    open fun onStop() {}
    open fun onDestroyView() { rootView = null }
    open fun onDestroy() { isDestroyed = true }
    open fun onSaveInstanceState(outState: Bundle) {}
}
