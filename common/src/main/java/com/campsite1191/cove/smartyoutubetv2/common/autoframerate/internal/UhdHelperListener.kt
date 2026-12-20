package com.campsite1191.cove.smartyoutubetv2.common.autoframerate.internal

/**
 * The interface that must be implemented and registered
 * with [UhdHelper.registerModeChangeListener] to find out the result of requested mode change.
 *
 * Callback will be issued on the Main/UI thread of the application.
 *
 * To unregister the listener, use [UhdHelper.unregisterDisplayModeChangeListener]
 */
interface UhdHelperListener {
    /**
     * Callback containing the result of the mode change after
     * [UhdHelper.setPreferredDisplayModeId] returns a true.
     *
     * @param mode The [DisplayHolder.Mode] object containing
     *             the mode switched to OR NULL if there was a timeout
     *             or internal error while changing the mode.
     */
    fun onModeChanged(mode: DisplayHolder.Mode?)
}
