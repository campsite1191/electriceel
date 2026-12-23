package com.campsite1191.cove.coroutines

import android.os.Looper
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import java.util.function.Consumer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import org.robolectric.Shadows

/**
 * The old Rx test sources as flows, for the Java tests: a source of values, and the ways they collected them.
 */
object TestFlows {
    private val sScope = CoroutineScope(SupervisorJob() + mainDispatcher())

    /**
     * The main thread when there's one (under Robolectric), so that delays run on its clock as in the app: otherwise inline.
     */
    private fun mainDispatcher(): CoroutineDispatcher {
        return try {
            if (Looper.getMainLooper() != null) Dispatchers.Main.immediate else Dispatchers.Unconfined
        } catch (e: Throwable) {
            Dispatchers.Unconfined
        }
    }

    @JvmStatic
    fun <T> just(vararg values: T): Flow<T> = values.asFlow()

    @JvmStatic
    fun <T> empty(): Flow<T> = emptyFlow()

    @JvmStatic
    fun <T> concat(first: Flow<T>, second: Flow<T>): Flow<T> = flow {
        emitAll(first)
        emitAll(second)
    }

    /**
     * A source that runs and ends, as the old fromRunnable: nothing emitted.
     */
    @JvmStatic
    fun unit(action: Runnable): Flow<Unit> = flow { action.run() }

    @JvmStatic
    fun <T> fromCallable(callback: Callable<T>): Flow<T> = flow { emit(callback.call()) }

    @JvmStatic
    fun <T> error(error: Throwable): Flow<T> = flow { throw error }

    @JvmStatic
    fun <T> never(): Flow<T> = flow { awaitCancellation() }

    @JvmStatic
    fun <T> collect(flow: Flow<T>): List<T> = await(flow)

    @JvmStatic
    fun <T> first(flow: Flow<T>): T = await(flow).first()

    /**
     * Waits for the flow to end, letting the main thread run what it has to (the scopes of the managers are on it): blocking it
     * instead would wait for work only it can run.
     */
    private fun <T> await(flow: Flow<T>): List<T> {
        val values = ArrayList<T>()
        val error = AtomicReference<Throwable>()
        val done = CountDownLatch(1)

        sScope.launch {
            try {
                flow.collect { values.add(it) }
            } catch (e: Throwable) {
                error.set(e)
            } finally {
                done.countDown()
            }
        }

        while (!done.await(10, TimeUnit.MILLISECONDS)) {
            try {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
            } catch (e: Throwable) {
                // No main thread here: nothing to run
            }
        }

        error.get()?.let { throw it }

        return values
    }

    /**
     * A source that gives nothing fails, as the old fromCallable did.
     */
    @JvmStatic
    fun <T> fromNullable(callback: Callable<T?>): Flow<T> = com.campsite1191.cove.util.coroutines.Coroutines.fromCallable { callback.call() }

    /**
     * Waits for the flow to end and gives the error it failed with.
     */
    @JvmStatic
    fun <T> awaitError(flow: Flow<T>): Throwable {
        try {
            await(flow)
        } catch (e: Throwable) {
            return e
        }

        throw AssertionError("The flow didn't fail")
    }

    @JvmStatic
    fun <T> single(flow: Flow<T>): T = await(flow).single()

    /**
     * Collects as the old subscribe did: as the source emits, on the thread it emits from (see TestSubject).
     */
    @JvmStatic
    fun <T> subscribe(flow: Flow<T>): Job {
        return sScope.launch { flow.collect { } }
    }

    @JvmStatic
    fun <T> subscribe(flow: Flow<T>, onNext: Consumer<T>): Job {
        return sScope.launch { flow.collect { onNext.accept(it) } }
    }

    @JvmStatic
    fun <T> subscribe(flow: Flow<T>, onNext: Consumer<T>, onError: Consumer<Throwable>, onComplete: Runnable): Job {
        return sScope.launch {
            try {
                flow.collect { onNext.accept(it) }
                onComplete.run()
            } catch (e: Throwable) {
                onError.accept(e)
            }
        }
    }

    @JvmStatic
    fun <T> subscribe(flow: Flow<T>, onNext: Consumer<T>, onError: Consumer<Throwable>): Job {
        return sScope.launch {
            try {
                flow.collect { onNext.accept(it) }
            } catch (e: Throwable) {
                onError.accept(e)
            }
        }
    }
}
