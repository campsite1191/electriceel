package com.campsite1191.cove.util.coroutines

import java.util.concurrent.BlockingQueue
import java.util.concurrent.Callable
import java.util.concurrent.FutureTask
import java.util.concurrent.RejectedExecutionHandler
import java.util.concurrent.RunnableFuture
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * A cancelled task leaves the queue at once. A ThreadPoolExecutor keeps it there until a thread takes it,
 * so tasks disposed while waiting fill a bounded queue and the next ones are rejected.
 */
internal open class RemoveOnCancelThreadPoolExecutor(
    corePoolSize: Int,
    maximumPoolSize: Int,
    keepAliveTime: Long,
    unit: TimeUnit,
    workQueue: BlockingQueue<Runnable>,
    handler: RejectedExecutionHandler
) : ThreadPoolExecutor(corePoolSize, maximumPoolSize, keepAliveTime, unit, workQueue, handler) {
    override fun <T> newTaskFor(runnable: Runnable, value: T): RunnableFuture<T> {
        return RemoveOnCancelTask(runnable, value)
    }

    override fun <T> newTaskFor(callable: Callable<T>): RunnableFuture<T> {
        return RemoveOnCancelTask(callable)
    }

    private open inner class RemoveOnCancelTask<T> : FutureTask<T> {
        constructor(callable: Callable<T>) : super(callable)

        constructor(runnable: Runnable, result: T) : super(runnable, result)

        override fun cancel(mayInterruptIfRunning: Boolean): Boolean {
            val cancelled = super.cancel(mayInterruptIfRunning)

            if (cancelled) {
                remove(this)
            }

            return cancelled
        }
    }
}
