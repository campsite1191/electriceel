package com.campsite1191.cove.util.coroutines

import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.RejectedExecutionHandler
import java.util.concurrent.ThreadPoolExecutor

/**
 * A task the full pool can't take runs on another thread (a cached pool by default, which grows as needed), never on the one that
 * submitted it. With ThreadPoolExecutor.CallerRunsPolicy, a task submitted on the main thread ran there while the pool was full
 * (e.g. while the sections loaded), and its work that waits (a request, a poToken) froze the app: an ANR.
 */
internal class OverflowPolicy(private val mOverflow: Executor) : RejectedExecutionHandler {
    constructor() : this(Executors.newCachedThreadPool())

    /**
     * @param mOverflow where the tasks the pool can't take run
     */
    override fun rejectedExecution(task: Runnable, executor: ThreadPoolExecutor) {
        if (executor.isShutdown) {
            throw RejectedExecutionException("The pool is shut down")
        }

        mOverflow.execute(task)
    }
}
