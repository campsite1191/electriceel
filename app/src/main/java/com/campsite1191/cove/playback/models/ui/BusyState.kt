package com.campsite1191.cove.playback.models.ui

import java.util.Collections
import java.util.WeakHashMap

/**
 * Whether the work a button starts is running (e.g. Check for updates, the waits of its retries included): the rows of the
 * buttons it's set on (see OptionItem#setBusyState) show a spinner while it is, wherever and whenever they're shown. On the main
 * thread.
 */
class BusyState {
    private val mListeners: MutableSet<Runnable> = Collections.newSetFromMap(WeakHashMap())
    private var mIsBusy = false

    fun isBusy(): Boolean = mIsBusy

    fun setBusy(isBusy: Boolean) {
        if (mIsBusy == isBusy) {
            return
        }

        mIsBusy = isBusy
        val listeners = synchronized(mListeners) { mListeners.toList() }
        listeners.forEach { it.run() }
    }

    /**
     * Called with each change of isBusy. Held weakly: the row that shows the state keeps its listener for as long as it's shown,
     * and nothing here keeps the row.
     */
    fun addListener(onChange: Runnable) {
        synchronized(mListeners) { mListeners.add(onChange) }
    }
}
