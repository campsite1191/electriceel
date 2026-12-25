package com.campsite1191.cove.manager

import android.util.Log
import com.campsite1191.cove.util.Utils
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

class TickleManager private constructor() {
    private val updateHandler: Runnable = { updateTickle() }

    // Usually listener is a view. So use weak refs to not hold it forever.
    private val listeners: MutableSet<TickleListener> = Collections.newSetFromMap(WeakHashMap())
    private val listenersLock = ReentrantLock()

    var isEnabled: Boolean = true
        set(value) {
            field = value
            updateTickle()
        }

    interface TickleListener {
        fun onTickle()
    }

    fun addListener(listener: TickleListener) {
        if ((listenersLock).withLock { listeners.add(listener) }) {
            if ((listenersLock).withLock { listeners.size } == 1) { // periodic callback not started yet
                updateTickle()
            } else if (isEnabled) {
                listener.onTickle() // first run
            }
        }
    }

    fun removeListener(listener: TickleListener) {
        (listenersLock).withLock { listeners.remove(listener) }
    }

    fun clear() {
        (listenersLock).withLock { listeners.clear() }
        updateTickle()
    }

    fun runTask(task: Runnable, delayMs: Long) {
        Utils.removeCallbacks(task)
        Utils.postDelayed(task, delayMs)
    }

    private fun updateTickle() {
        Utils.removeCallbacks(updateHandler)

        val listeners = (listenersLock).withLock { listeners.toList() }

        if (isEnabled && listeners.isNotEmpty()) {
            listeners.forEach { listener -> listener.onTickle() }

            // Align tickle by clock minutes
            val timeMillis = System.currentTimeMillis()
            val delayMs = 60_000 - timeMillis % 60_000
            Log.d(TAG, String.format("Updating tickle in %s ms...", delayMs))
            Utils.postDelayed(updateHandler, delayMs)
        }
    }

    companion object {
        private val TAG: String = TickleManager::class.java.simpleName
        private var singleton: TickleManager? = null

        val instance: TickleManager get() = singleton ?: TickleManager().also { singleton = it }
    }
}
