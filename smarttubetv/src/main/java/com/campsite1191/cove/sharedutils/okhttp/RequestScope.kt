package com.campsite1191.cove.sharedutils.okhttp

import okhttp3.Call
import java.util.ArrayList

/**
 * The calls one task makes on its thread (see RequestScopeInterceptor), so cancelling the task cancels them.<br></br>
 * Interrupting the thread doesn't stop a call that waits on a connect: it holds the thread to the connect timeout.
 * Cancelling the call closes its socket.
 */
class RequestScope {
    private val mCalls = ArrayList<Call>()
    private var mIsCancelled = false

    /**
     * Makes this the scope of the calls on this thread until [exit]
     * @return the scope it replaces, to give back to [exit]
     */
    fun enter(): RequestScope? {
        val previous = sCurrent.get()
        sCurrent.set(this)
        return previous
    }

    fun exit(previous: RequestScope?) {
        if (previous != null) {
            sCurrent.set(previous)
        } else {
            sCurrent.remove()
        }

        synchronized(this) {
            mCalls.clear()
        }
    }

    /**
     * A call made after the cancel is cancelled at once
     */
    fun add(call: Call) {
        synchronized(this) {
            if (!mIsCancelled) {
                mCalls.add(call)
                return
            }
        }

        call.cancel()
    }

    /**
     * The task was cancelled (e.g. its observer disposed, see RxHelper#create): nobody waits for what it gets any more
     */
    @Synchronized
    fun isCancelled(): Boolean {
        return mIsCancelled
    }

    fun cancel() {
        val calls: List<Call> = synchronized(this) {
            mIsCancelled = true
            val copy = ArrayList(mCalls)
            mCalls.clear()
            copy
        }

        for (call in calls) {
            call.cancel()
        }
    }

    companion object {
        private val sCurrent = ThreadLocal<RequestScope?>()

        /**
         * The scope of the task running on this thread or null
         */
        @JvmStatic
        fun current(): RequestScope? {
            return sCurrent.get()
        }
    }
}
