package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui

import com.campsite1191.cove.sharedutils.misc.WeakHashSet

/**
 * Whether the work a button starts is running (e.g. Check for updates, the waits of its retries included): the rows of the
 * buttons it's set on (see OptionItem#setBusyState) show a spinner while it is, wherever and whenever they're shown. On the main
 * thread.
 */
class BusyState {
    private val mListeners = WeakHashSet<Runnable>()
    private var mIsBusy = false

    fun isBusy(): Boolean = mIsBusy

    fun setBusy(isBusy: Boolean) {
        if (mIsBusy == isBusy) {
            return
        }

        mIsBusy = isBusy
        mListeners.forEach { it.run() }
    }

    /**
     * Called with each change of isBusy. Held weakly: the row that shows the state keeps its listener for as long as it's shown,
     * and nothing here keeps the row.
     */
    fun addListener(onChange: Runnable) {
        mListeners.add(onChange)
    }
}
