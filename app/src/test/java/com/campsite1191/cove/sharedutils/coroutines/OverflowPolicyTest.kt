package com.campsite1191.cove.util.coroutines

import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OverflowPolicyTest {
    private val mRelease = CountDownLatch(1)
    private lateinit var mOverflow: ExecutorService
    private lateinit var mExecutor: ThreadPoolExecutor

    @Before
    fun setUp() {
        mOverflow = Executors.newSingleThreadExecutor()
        // One thread, one queue slot: the third task is the overflow's
        mExecutor = RemoveOnCancelThreadPoolExecutor(
            1,
            1,
            60L,
            TimeUnit.SECONDS,
            LinkedBlockingQueue<Runnable>(1),
            OverflowPolicy(mOverflow)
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
        mExecutor.submit(Runnable {})
    }

    @After
    fun tearDown() {
        mRelease.countDown()
        mExecutor.shutdownNow()
        mOverflow.shutdownNow()
    }

    @Test
    fun taskOfTheFullPoolRunsOnTheOverflowNotTheCaller() {
        val ranOn = AtomicReference<Thread>()
        val ran = CountDownLatch(1)

        mExecutor.submit(
            Runnable {
                ranOn.set(Thread.currentThread())
                ran.countDown()
            }
        )

        assertTrue(ran.await(5, TimeUnit.SECONDS))
        assertNotNull(ranOn.get())
        assertNotSame(Thread.currentThread(), ranOn.get())
    }

    @Test
    fun taskOfTheFullPoolStillRunsWhileThePoolWaits() {
        val ran = CountDownLatch(1)

        // The pool's thread is held (mRelease): the task doesn't wait for it
        mExecutor.submit(Runnable { ran.countDown() })

        assertTrue(ran.await(5, TimeUnit.SECONDS))
    }

    @Test
    fun cancelledOverflowTaskDoesNotRun() {
        val holdOverflow = CountDownLatch(1)
        mOverflow.submit(
            Callable {
                holdOverflow.await()
                null
            }
        )
        val ran = AtomicReference<Boolean>(false)

        mExecutor.submit(Runnable { ran.set(true) }).cancel(false)
        holdOverflow.countDown()
        mOverflow.shutdown()

        assertTrue(mOverflow.awaitTermination(5, TimeUnit.SECONDS))
        assertSame(false, ran.get())
    }

    @Test(expected = RejectedExecutionException::class)
    fun shutDownPoolStillRejects() {
        val executor = RemoveOnCancelThreadPoolExecutor(
            1,
            1,
            60L,
            TimeUnit.SECONDS,
            LinkedBlockingQueue<Runnable>(1),
            OverflowPolicy(mOverflow)
        )
        executor.shutdown()

        executor.submit(Runnable {})
    }
}
