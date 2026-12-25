package com.campsite1191.cove.util.cronet

import com.campsite1191.cove.util.coroutines.singleThreadExecutor
import android.os.SystemClock
import android.util.Log
import androidx.annotation.VisibleForTesting
import java.nio.ByteBuffer
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import org.chromium.net.CronetEngine
import org.chromium.net.CronetException
import org.chromium.net.UrlRequest
import org.chromium.net.UrlResponseInfo
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * A server's name is looked up, and a connection to it made, on Cronet's engine ahead of the requests that go to it: a request for
 * nothing (see PATH), dropped at its answer. Cronet looks names up itself and keeps its own host cache, so a lookup made elsewhere
 * (e.g. through OkHttp's resolver, as the stream's server is when a video's formats come) leaves its first request to look the name
 * up again: of the 33 lookups of 0.5 s or more in 1,339 starts (69 submissions to 2026-12-11), 23 were Cronet's, 16 of them of a
 * name looked up seconds to hours before ("DNS 932 ms, host seen 0 s ago", 7QTBFA8C). The connection made stays in the engine's
 * pool for the request that follows (a median 133 ms of connect and TLS after the lookup, 474 ms at the 90th percentile).
 * <p>
 * Only on an engine made already (see CronetManager#peekEngine): one isn't made for this, the player that doesn't use Cronet has
 * none.
 */
internal object CronetHostWarmUp {
    private val TAG = CronetHostWarmUp::class.java.simpleName

    /**
     * Answered with 204 and no body by Google's media and web servers
     */
    private const val PATH = "/generate_204"

    /**
     * A name warmed up isn't again this soon: its lookup is cached and its connection kept (e.g. a video's formats fetched ahead, then
     * taken at its start)
     */
    @VisibleForTesting
    const val AGAIN_MS = 30_000L
    private const val MAX_HOSTS = 32

    /**
     * By name, when it was last warmed up (elapsed realtime). Guarded by itself.
     */
    private val warmedUp: MutableMap<String?, Long> = HashMap()
    private val warmedUpLock = ReentrantLock()

    /**
     * The callbacks' thread, made at the first one. Guarded by warmedUp.
     */
    private var executor: ExecutorService? = null

    /**
     * Never throws: what fails here is the request's own to meet.
     *
     * @param host e.g. rr3---sn-4g5e6nzl.googlevideo.com, null for none
     */
    fun warmUp(host: String?) {
        val engine = CronetManager.peekEngine()

        if (engine == null || host == null || host.isEmpty()) {
            return
        }

        val warmUpExecutor = (warmedUpLock).withLock {
            if (!isDue(host, SystemClock.elapsedRealtime())) {
                return
            }

            executor ?: singleThreadExecutor("CronetHostWarmUp", isDaemon = true).also { executor = it }
        }

        try {
            engine.newUrlRequestBuilder("https://$host$PATH", DropAnswer(), warmUpExecutor)
                .setHttpMethod("HEAD")
                .build()
                .start()
        } catch (e: RuntimeException) {
            Log.d(TAG, "Can't warm up $host: ${e.message}")
        }
    }

    /**
     * The name wasn't warmed up within AGAIN_MS: noted as warmed up now. Under warmedUp's lock.
     */
    @VisibleForTesting
    fun isDue(host: String?, nowMs: Long): Boolean {
        val lastMs = warmedUp[host]

        if (lastMs != null && nowMs - lastMs < AGAIN_MS) {
            return false
        }

        // A few names a video: the oldest ones were of videos long gone
        if (warmedUp.size >= MAX_HOSTS) {
            warmedUp.clear()
        }

        warmedUp[host] = nowMs

        return true
    }

    @VisibleForTesting
    fun resetForTesting() {
        (warmedUpLock).withLock {
            warmedUp.clear()
        }
    }

    /**
     * The lookup and the connection are what it's for: its answer, whatever it is, is dropped
     */
    private class DropAnswer : UrlRequest.Callback() {
        override fun onRedirectReceived(request: UrlRequest, info: UrlResponseInfo, newLocationUrl: String) {
            request.cancel()
        }

        override fun onResponseStarted(request: UrlRequest, info: UrlResponseInfo) {
            request.cancel()
        }

        override fun onReadCompleted(request: UrlRequest, info: UrlResponseInfo, byteBuffer: ByteBuffer) {
            request.cancel()
        }

        override fun onSucceeded(request: UrlRequest, info: UrlResponseInfo) {
            // Nothing to do with it
        }

        override fun onFailed(request: UrlRequest, info: UrlResponseInfo, error: CronetException) {
            // The player's request meets the same, and tells it
        }
    }
}
