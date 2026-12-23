package com.campsite1191.cove.manager

import android.util.Log
import com.campsite1191.cove.util.Utils
import java.util.Collections
import java.util.WeakHashMap

class TickleManager private constructor() {
    private val mUpdateHandler: Runnable = Runnable { updateTickle() }

    // Usually listener is a view. So use weak refs to not hold it forever.
    private val mListeners: MutableSet<TickleListener> = Collections.newSetFromMap(WeakHashMap())

    var isEnabled: Boolean = true
        set(value) {
            field = value
            updateTickle()
        }

    interface TickleListener {
        fun onTickle()
    }

    fun addListener(listener: TickleListener) {
        if (synchronized(mListeners) { mListeners.add(listener) }) {
            if (synchronized(mListeners) { mListeners.size } == 1) { // periodic callback not started yet
                updateTickle()
            } else if (isEnabled) {
                listener.onTickle() // first run
            }
        }
    }

    fun removeListener(listener: TickleListener) {
        synchronized(mListeners) { mListeners.remove(listener) }
    }

    fun clear() {
        synchronized(mListeners) { mListeners.clear() }
        updateTickle()
    }

    fun runTask(task: Runnable, delayMs: Long) {
        Utils.removeCallbacks(task)
        Utils.postDelayed(task, delayMs)
    }

    private fun updateTickle() {
        Utils.removeCallbacks(mUpdateHandler)

        val listeners = synchronized(mListeners) { mListeners.toList() }

        if (isEnabled && listeners.isNotEmpty()) {
            listeners.forEach { listener -> listener.onTickle() }

            // Align tickle by clock minutes
            val timeMillis = System.currentTimeMillis()
            val delayMs = 60_000 - timeMillis % 60_000
            Log.d(TAG, String.format("Updating tickle in %s ms...", delayMs))
            Utils.postDelayed(mUpdateHandler, delayMs)
        }
    }

    companion object {
        private val TAG: String = TickleManager::class.java.simpleName
        private var sInstance: TickleManager? = null

                fun instance(): TickleManager {
            return sInstance ?: TickleManager().also { sInstance = it }
        }
    }
}
