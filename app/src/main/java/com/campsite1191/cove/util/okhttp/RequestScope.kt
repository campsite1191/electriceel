package com.campsite1191.cove.util.okhttp

import okhttp3.Call
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * The calls one task makes on its thread (see RequestScopeInterceptor), so cancelling the task cancels them.<br></br>
 * Interrupting the thread doesn't stop a call that waits on a connect: it holds the thread to the connect timeout.
 * Cancelling the call closes its socket.
 */
class RequestScope {
    private val stateLock = ReentrantLock()
    private val pendingCalls = ArrayList<Call>()
    private var cancelled = false

    /**
     * Makes this the scope of the calls on this thread until [exit]
     * @return the scope it replaces, to give back to [exit]
     */
    fun enter(): RequestScope? {
        val previous = currentScope.get()
        currentScope.set(this)
        return previous
    }

    fun exit(previous: RequestScope?) {
        if (previous != null) {
            currentScope.set(previous)
        } else {
            currentScope.remove()
        }

        (stateLock).withLock {
            pendingCalls.clear()
        }
    }

    /**
     * A call made after the cancel is cancelled at once
     */
    fun add(call: Call) {
        (stateLock).withLock {
            if (!cancelled) {
                pendingCalls.add(call)
                return
            }
        }

        call.cancel()
    }

    /**
     * The task was cancelled (e.g. its observer disposed, see Coroutines#create): nobody waits for what it gets any more
     */
    fun isCancelled(): Boolean = stateLock.withLock { cancelled }

    fun cancel() {
        val calls: List<Call> = (stateLock).withLock {
            cancelled = true
            val copy = ArrayList(pendingCalls)
            pendingCalls.clear()
            copy
        }

        for (call in calls) {
            call.cancel()
        }
    }

    companion object {
        private val currentScope = ThreadLocal<RequestScope?>()

        /**
         * The scope of the task running on this thread or null
         */
        fun current(): RequestScope? = currentScope.get()
    }
}
