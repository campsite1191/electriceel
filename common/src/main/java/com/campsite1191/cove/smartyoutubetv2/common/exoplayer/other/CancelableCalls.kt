package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import androidx.annotation.VisibleForTesting
import java.util.Collections
import java.util.WeakHashMap
import okhttp3.Call
import okhttp3.Request

/**
 * The player's OkHttp calls, each canceled with its load (see #install). A seek cancels the loads going on, but
 * OkHttp's socket read doesn't end on the loader thread's interrupt, as Cronet's wait does: a request the server held (a live
 * stream's next segment) kept the seek waiting until it was answered or timed out. On 2026-11-15, the first rewind at a live stream's
 * head played again 1.6-5 s after the key over OkHttp, the default engine on SHIELD, and 0.3-0.6 s over Cronet.<br></br>
 * ExoPlayer 2's Loader told a canceled load's thread to a listener; Media3's Loader has no such hook, so a watcher polls the
 * load thread's interrupt flag instead (Media3's Loader interrupts that thread on cancel) and cancels the call then.
 */
class CancelableCalls(private val delegate: Call.Factory) : Call.Factory {
    override fun newCall(request: Request): Call {
        val call = delegate.newCall(request)

        // A load's: made on its loader's thread, or on one of its own for it (see HedgedDataSource, which tells it as the load's),
        // found by the loader's thread. Media3's loaders aren't told apart by CurrentLoad (see CurrentLoad), so theirs are found
        // by their thread's name ("ExoPlayer:Loader:...").
        // Not a prefetch's (see SabrLivePrefetcher), which no load waits for.
        var loadThread = CurrentLoad.getCurrentLoadThread()

        if (loadThread == null && Thread.currentThread().name.startsWith("ExoPlayer:Loader:")) {
            loadThread = Thread.currentThread()
        }

        if (loadThread != null) {
            calls[loadThread] = call
            watch(loadThread, call)
        }

        return call
    }

    companion object {
        private const val WATCH_MS = 10 * 60_000L

        /**
         * The newest call of each loader's thread, kept until the thread is gone
         */
        private val calls: MutableMap<Thread, Call> = Collections.synchronizedMap(WeakHashMap())

        /**
         * Before any player's calls: the loads canceled from then on abort their call. Kept for the callers that install it: the
         * watcher above needs no installation, a call is watched from when it's made on a load's thread.
         */
        @JvmStatic
        fun install() {
            // Nothing to install: see the class javadoc
        }

        /**
         * Cancels the call if its load's thread is interrupted (a canceled load, see the class javadoc), till another call takes
         * the thread's place or the wait runs out: a load's response may be read for a long while.
         */
        private fun watch(loadThread: Thread, call: Call) {
            val watcher = Thread({
                val deadline = System.currentTimeMillis() + WATCH_MS

                while (System.currentTimeMillis() < deadline) {
                    if (calls[loadThread] !== call || call.isCanceled()) {
                        return@Thread
                    }

                    if (loadThread.isInterrupted) {
                        call.cancel()
                        return@Thread
                    }

                    try {
                        Thread.sleep(5)
                    } catch (e: InterruptedException) {
                        return@Thread
                    }
                }
            }, "CancelableCallsWatch")

            watcher.isDaemon = true
            watcher.start()
        }

        /**
         * The canceled load's call, if it made one: cancel() ends a read blocked on its socket at once. A call that's over already isn't
         * affected. One the load makes after the cancel isn't canceled: it runs its course, as every call did before.
         */
        @VisibleForTesting
        @JvmStatic
        fun onLoadCanceled(loadThread: Thread) {
            val call = calls.remove(loadThread)

            call?.cancel()
        }

        @VisibleForTesting
        @JvmStatic
        fun getCall(thread: Thread): Call? = calls[thread]
    }
}
