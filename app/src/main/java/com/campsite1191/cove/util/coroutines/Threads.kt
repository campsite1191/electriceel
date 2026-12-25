package com.campsite1191.cove.util.coroutines

import android.os.Process
import java.util.concurrent.ExecutorService
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

internal fun threadFactory(
    name: String? = null,
    isDaemon: Boolean = false,
    priority: Int? = null
): ThreadFactory = ThreadFactory { runnable ->
    thread(start = false, isDaemon = isDaemon, name = name) {
        priority?.let(Process::setThreadPriority)
        runnable.run()
    }
}

internal fun singleThreadExecutor(name: String? = null, isDaemon: Boolean = false): ExecutorService = ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, LinkedBlockingQueue(), threadFactory(name, isDaemon))

internal fun fixedThreadPool(
    size: Int,
    name: String? = null,
    isDaemon: Boolean = false,
    priority: Int? = null
): ExecutorService = ThreadPoolExecutor(size, size, 0L, TimeUnit.MILLISECONDS, LinkedBlockingQueue(), threadFactory(name, isDaemon, priority))

internal fun cachedThreadPool(name: String? = null, isDaemon: Boolean = false): ThreadPoolExecutor = ThreadPoolExecutor(0, Int.MAX_VALUE, 60L, TimeUnit.SECONDS, SynchronousQueue(), threadFactory(name, isDaemon))
