package com.campsite1191.cove.util.coroutines

import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RemoveOnCancelThreadPoolExecutorTest {
    private val mRelease = CountDownLatch(1)
    private lateinit var mExecutor: ThreadPoolExecutor

    @Before
    fun setUp() {
        // One thread, one queue slot, rejects when both are taken
        mExecutor = RemoveOnCancelThreadPoolExecutor(
            1,
            1,
            60L,
            TimeUnit.SECONDS,
            LinkedBlockingQueue<Runnable>(1),
            ThreadPoolExecutor.AbortPolicy()
        )

        val started = CountDownLatch(1)
        mExecutor.submit(
            Callable {
                started.countDown()
                mRelease.await()
                null
            }
        )
        assertTrue(started.await(5, TimeUnit.SECONDS))
    }

    @After
    fun tearDown() {
        mRelease.countDown()
        mExecutor.shutdownNow()
    }

    @Test
    fun cancelledTaskLeavesTheQueue() {
        val queued = mExecutor.submit(Runnable {})
        assertEquals(1, mExecutor.queue.size)

        queued.cancel(true)

        assertEquals(0, mExecutor.queue.size)
    }

    @Test
    fun cancelledTaskFreesItsSlotForTheNextOne() {
        mExecutor.submit(Runnable {}).cancel(true)

        // Rejected (RejectedExecutionException) if the cancelled task still held the only slot
        mExecutor.submit(Runnable {})

        assertEquals(1, mExecutor.queue.size)
    }

    @Test
    fun cancelledRunnableLeavesTheQueue() {
        val queued = mExecutor.submit(Runnable {})

        queued.cancel(false)

        assertEquals(0, mExecutor.queue.size)
    }
}
