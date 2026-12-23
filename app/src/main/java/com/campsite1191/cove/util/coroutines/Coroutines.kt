package com.campsite1191.cove.util.coroutines

import android.util.Log
import com.campsite1191.cove.util.coroutines.Coroutines.concatMapEager
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.okhttp.RequestScope
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The coroutine equivalents of the old Rx helpers: sources that run their work off the main thread and hand their results back to it,
 * and the scopes that own the launched work. A stream is a [Flow], a cancellable task a [Job].
 *
 * <a href="https://medium.com/android-news/rxjava-schedulers-what-when-and-how-to-use-it-6cfc27293add">Info about schedulers</a>
 */
object Coroutines {
    /**
     * Why a request on this thread gave nothing to read and from which host, as the requests' layer knows it (see
     * RetrofitHelper#takeFailureReason): an HTTP error or a refused connection. Null when the requests answered (an empty result is
     * one), or none was made. Taken once.
     */
    fun interface NoResultReason {
        fun take(): String?
    }

    private val TAG = Coroutines::class.java.simpleName

    /**
     * Of a source that gave nothing (see fromCallable): the error's message, followed by why when it's known (see NoResultReason)
     */
    const val NULL_RESULT = "fromNullable result is null"

    /**
     * Why the last request on a thread gave nothing, e.g. "HTTP 429 (www.youtube.com)": set by the requests' layer (see
     * RetrofitHelper), null for none
     */
    @Volatile
    private var sNoResultReason: NoResultReason? = null

    /**
     * A source that gives nothing says why after NULL_RESULT, e.g. "fromNullable result is null: HTTP 429 (www.youtube.com)": the
     * messages shown said nothing of the server that refused (electriceel#157)
     */
    @JvmStatic
    fun setNoResultReason(reason: NoResultReason?) {
        sNoResultReason = reason
    }

    /**
     * NULL_RESULT, with why after it when it's known: the code that tells an empty result by NULL_RESULT still does
     */
    private fun nullResultMessage(prefix: String): String {
        val source = sNoResultReason
        val reason = source?.take()

        return if (reason != null) "$prefix: $reason" else prefix
    }

    private fun clearNoResultReason() {
        val source = sNoResultReason

        if (source != null) {
            source.take()
        }
    }

    @Volatile
    private var sCachedExecutor: ThreadPoolExecutor? = null

    /**
     * Of the tasks the user waits on (see #fromCallableNow): a thread each, idle ones kept a minute
     */
    @Volatile
    private var sNowExecutor: ThreadPoolExecutor? = null

    /**
     * Of the tasks the app runs off the main thread, a thread each while they wait: the old pool's, bounded, is for the sources that
     * are read as they come (see fromCallable).
     */
    private val io: CoroutineDispatcher by lazy {
        val cores = Runtime.getRuntime().availableProcessors()
        val corePoolSize = 2.coerceAtLeast(cores.coerceAtMost(4))
        val maxPoolSize = 4.coerceAtLeast((cores * 2).coerceAtMost(8))

        // Bounded so maxPoolSize is actually reachable under load - an unbounded queue starves pool growth entirely.
        val queueCapacity = corePoolSize * 4

        // A cancelled task leaves the queue at once rather than holding its place until a thread takes it. One the full pool can't
        // take runs on another thread, never on the caller's: that may be the main thread (see OverflowPolicy).
        val executor = RemoveOnCancelThreadPoolExecutor(
            corePoolSize,
            maxPoolSize,
            60L,
            TimeUnit.SECONDS,
            LinkedBlockingQueue<Runnable>(queueCapacity),
            OverflowPolicy()
        )
        executor.allowCoreThreadTimeOut(true)
        sCachedExecutor = executor
        executor.asCoroutineDispatcher()
    }

    /**
     * As Executors.newCachedThreadPool: no queue, a thread for each task that finds none idle.
     */
    private val now: CoroutineDispatcher by lazy {
        val executor = ThreadPoolExecutor(0, Int.MAX_VALUE, 60L, TimeUnit.SECONDS, SynchronousQueue<Runnable>())
        sNowExecutor = executor
        executor.asCoroutineDispatcher()
    }

    /**
     * Of the long running tasks: a thread each, as the old newThread scheduler gave them (see createLong).
     */
    private val longTasks: CoroutineDispatcher by lazy {
        Executors.newCachedThreadPool().asCoroutineDispatcher()
    }

    /**
     * The main thread, when the app has one: a plain JVM test has none, and runs on the default pool then.
     */
    private val main: CoroutineDispatcher by lazy {
        try {
            Dispatchers.Main.immediate
        } catch (e: Throwable) {
            Dispatchers.Default
        }
    }

    /**
     * The scope of the work started without a caller to own it, as the old subscriptions that were never disposed: a failing task
     * doesn't cancel the others.
     */
    private val appScope: CoroutineScope by lazy {
        CoroutineScope(SupervisorJob() + main + CoroutineExceptionHandler { _, error -> handleGlobalError(error) })
    }

    /**
     * Catches the errors thrown after the collector is cancelled, which nothing else can catch, as the old Rx error handler did.
     */
    private fun handleGlobalError(e: Throwable) {
        when {
            e is CancellationException -> Unit
            e.cause is SocketException || e.cause is SocketTimeoutException || e.cause is UnknownHostException -> {
                Log.e(TAG, "Network error", e.cause)
            }
            e is IOException -> Unit // fine, irrelevant network problem or API that throws on cancellation
            e is InterruptedException -> Unit // fine, some blocking code was interrupted by a dispose call
            e is NullPointerException && e.stackTrace.isNotEmpty() &&
                Helpers.equals(e.stackTrace[0].className, "java.net.SocksSocketImpl") -> Unit // Proxy connection error?
            e is NullPointerException || e is IllegalArgumentException || e is IllegalStateException -> {
                // that's likely a bug in the application or in a custom operator
                Thread.currentThread().uncaughtExceptionHandler?.uncaughtException(Thread.currentThread(), e)
                    ?: Log.e(TAG, "Uncaught error", e)
            }
            else -> Log.e(TAG, "Uncaught error", e)
        }
    }

    /**
     * What the threads of the tasks are busy with right now, e.g. "pool 4 of 4 busy, 6 queued, 1 now": a task given to the pool waits
     * for one of its threads (see #io), one the user waits on doesn't (see #fromCallableNow). Null before any task ran.
     */
    @JvmStatic
    fun describeLoad(): String? {
        val pool = sCachedExecutor
        val now = sNowExecutor

        if (pool == null && now == null) {
            return null
        }

        val result = StringBuilder()

        if (pool != null) {
            result.append("pool ").append(pool.activeCount).append(" of ").append(pool.poolSize).append(" busy, ")
                .append(pool.queue.size).append(" queued")
        }

        if (now != null) {
            result.append(if (result.length > 0) ", " else "").append(now.activeCount).append(" now")
        }

        return result.toString()
    }

    @JvmStatic
    fun disposeActions(vararg actions: Job?) {
        for (action in actions) {
            if (isActionRunning(action)) {
                action!!.cancel()
            }
        }
    }

    @JvmStatic
    fun disposeActions(actions: MutableList<Job?>?) {
        if (actions != null) {
            for (action in actions) {
                if (isActionRunning(action)) {
                    action!!.cancel()
                }
            }
            actions.clear()
        }
    }

    /**
     * NOTE: Don't use it to check that action in completed inside other action (scrollEnd bug).
     */
    @JvmStatic
    fun isAnyActionRunning(vararg actions: Job?): Boolean {
        for (action in actions) {
            if (isActionRunning(action)) {
                return true
            }
        }

        return false
    }

    /**
     * NOTE: Don't use it to check that action in completed inside other action (scrollEnd bug).
     */
    @JvmStatic
    fun isAnyActionRunning(actions: MutableList<Job?>?): Boolean {
        if (actions != null) {
            for (action in actions) {
                if (isActionRunning(action)) {
                    return true
                }
            }
        }

        return false
    }

    private fun isActionRunning(action: Job?): Boolean {
        return action != null && action.isActive
    }

    @JvmStatic
    fun <T> execute(flow: Flow<T>, onResult: OnResult<T>?, onError: OnError?, onFinish: Runnable?): Job {
        val resultCallback: OnResult<T> = onResult ?: OnResult { }
        val errorCallback: OnError = onError ?: OnError { error ->
            Log.e(TAG, String.format("Execute error: %s", error?.message))
        }
        val finishCallback: Runnable = onFinish ?: Runnable { }

        var failure: Throwable? = null
        val job = appScope.launch {
            try {
                flow.collect { result -> resultCallback.onResult(result) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                failure = e
            }
        }

        // After it ends, as the old Disposable was disposed before onComplete: the code that checks whether the action runs
        // there (see isAnyActionRunning) reads false.
        job.invokeOnCompletion { cause ->
            if (cause == null) {
                val error = failure

                if (error == null) {
                    finishCallback.run()
                } else {
                    errorCallback.onError(error)
                }
            }
        }

        return job
    }

    @JvmStatic
    fun <T> execute(flow: Flow<T>): Job {
        return execute(flow, null, null, null)
    }

    @JvmStatic
    fun <T> execute(flow: Flow<T>, onResult: OnResult<T>?, onError: OnError?): Job {
        return execute(flow, onResult, onError, null)
    }

    @JvmStatic
    fun <T> execute(flow: Flow<T>, onError: OnError?): Job {
        return execute(flow, null, onError, null)
    }

    @JvmStatic
    fun <T> execute(flow: Flow<T>, onFinish: Runnable?): Job {
        return execute(flow, null, null, onFinish)
    }

    @JvmStatic
    fun <T> execute(flow: Flow<T>, onError: OnError?, onFinish: Runnable?): Job {
        return execute(flow, null, onError, onFinish)
    }

    /**
     * The coroutine form of Observable#subscribe: collects [this] on the main thread, as the old streams were observed there.
     */
    @JvmStatic
    fun <T> Flow<T>.subscribe(): Job {
        return execute(this)
    }

    @JvmStatic
    fun <T> Flow<T>.subscribe(onNext: (T) -> Unit): Job {
        val onResultCallback = OnResult<T> { result -> onNext(result!!) }
        return execute(this, onResultCallback, null)
    }

    @JvmStatic
    fun <T> Flow<T>.subscribe(onNext: (T) -> Unit, onError: (Throwable) -> Unit): Job {
        val onResultCallback = OnResult<T> { result -> onNext(result!!) }
        val onErrorCallback = OnError { error -> onError(error!!) }
        return execute(this, onResultCallback, onErrorCallback)
    }

    @JvmStatic
    fun <T> Flow<T>.subscribe(onNext: (T) -> Unit, onError: (Throwable) -> Unit, onComplete: () -> Unit): Job {
        val onResultCallback = OnResult<T> { result -> onNext(result!!) }
        val onErrorCallback = OnError { error -> onError(error!!) }
        return execute(this, onResultCallback, onErrorCallback, Runnable(onComplete))
    }

    @JvmStatic
    fun startInterval(callback: Runnable, periodSec: Int): Job {
        return interval(periodSec.toLong(), TimeUnit.SECONDS)
            .onEach { callback.run() }
            .catch { error -> Log.e(TAG, String.format("startInterval error: %s", error.message)) }
            .launchIn(appScope)
    }

    @JvmStatic
    fun runAsync(callback: Runnable): Job {
        return appScope.launch(io) {
            try {
                callback.run()
            } catch (e: CancellationException) {
                throw e
            } catch (error: Throwable) {
                Log.e(TAG, error.message ?: "null")
            }
        }
    }

    @JvmStatic
    fun runAsync(callback: Runnable, delayMs: Long): Job {
        return appScope.launch {
            delay(delayMs)
            withContext(io) {
                try {
                    callback.run()
                } catch (e: CancellationException) {
                    throw e
                } catch (error: Throwable) {
                    Log.e(TAG, error.message ?: "null")
                }
            }
        }
    }

    @JvmStatic
    fun runAsyncUser(callback: Runnable): Job {
        return runAsyncUser(callback, null, null)
    }

    @JvmStatic
    fun runAsyncUser(callback: Runnable, onFinish: Runnable?): Job {
        return runAsyncUser(callback, null, onFinish)
    }

    @JvmStatic
    fun runUser(callback: Runnable?): Job {
        return runAsyncUser(Runnable { }, null, callback)
    }

    @JvmStatic
    fun runAsyncUser(callback: Runnable, onError: OnError?, onFinish: Runnable?): Job {
        return appScope.launch {
            try {
                withContext(io) { callback.run() }
                onFinish?.run()
            } catch (e: CancellationException) {
                throw e
            } catch (error: Throwable) {
                onError?.onError(error)
            }
        }
    }

    /**
     * A source of values read on [io], emitted to the main thread, and cancellable: cancelling it cancels the requests it makes (see
     * RequestScope).
     */
    @JvmStatic
    fun <T> create(source: suspend (FlowCollector<T>) -> Unit): Flow<T> {
        return cancellable(source).flowOn(io)
    }

    /**
     * Long running sources: a thread of their own, never the pool's (e.g. SponsorBlock not responding).
     */
    @JvmStatic
    fun <T> createLong(source: suspend (FlowCollector<T>) -> Unit): Flow<T> {
        return cancellable(source).flowOn(longTasks)
    }

    /**
     * Cancelling the collector cancels the requests the source makes (see RequestScope), even while its thread waits on one.
     * The interrupt of a cancellation doesn't reach a request that waits on a connect: it holds the thread to the timeout.
     */
    private fun <T> cancellable(source: suspend (FlowCollector<T>) -> Unit): Flow<T> {
        return flow {
            val scope = RequestScope()
            // A child that is cancelled as soon as this flow is: a plain Job reaches its final state at once, so the calls are
            // cancelled while the source's thread still waits on one.
            val watcher = Job(currentCoroutineContext()[Job])
            watcher.invokeOnCompletion { cause ->
                if (cause is CancellationException) {
                    scope.cancel()
                }
            }

            val previous = scope.enter()

            try {
                source(this)
            } finally {
                watcher.complete()
                scope.exit(previous)
            }
        }
    }

    @JvmStatic
    fun <T> fromCallable(callback: suspend () -> T?): Flow<T> {
        return fromNullable(callback)
    }

    /**
     * As {@link #fromCallable}, on a thread of its own: a task the user waits on (e.g. the formats of the video opened) doesn't queue
     * behind the pool's others. The pool takes 4 at a time on most devices and 16 more before it grows: a video opened as the app
     * started waited 7.4-13.4 s for one of its threads before its fetch began (CGHFJ3BZ).
     */
    @JvmStatic
    fun <T> fromCallableNow(callback: suspend () -> T?): Flow<T> {
        return cancellable(nullableSource(callback)).flowOn(now)
    }

    @JvmStatic
    fun <T> fromIterable(source: Iterable<T>): Flow<T> {
        return flow { source.forEach { emit(it) } }.flowOn(io)
    }

    @JvmStatic
    fun fromRunnable(callback: Runnable): Flow<Unit> {
        return create { callback.run() }
    }

    private fun <T> fromNullable(callback: suspend () -> T?): Flow<T> {
        return create(nullableSource(callback))
    }

    private fun <T> nullableSource(callback: suspend () -> T?): suspend (FlowCollector<T>) -> Unit {
        return { emitter ->
            // Of a task before on this thread
            clearNoResultReason()
            val result = callback()

            if (result != null) {
                emitter.emit(result)
            } else {
                val message = nullResultMessage(NULL_RESULT)
                // Essential part to notify about problems. Don't remove!
                Log.e(TAG, message)
                throw IllegalStateException(message)
            }
        }
    }

    @JvmStatic
    fun interval(period: Long, unit: TimeUnit): Flow<Long> {
        return flow {
            var count = 0L
            while (true) {
                delay(unit.toMillis(period))
                emit(count++)
            }
        }.flowOn(Dispatchers.Default)
    }

    /**
     * The failure of a source: the old emitter's tryOnError.
     */
    @JvmStatic
    fun onError(msg: String): Nothing {
        throw IllegalStateException(msg)
    }

    /**
     * Runs once, shared by every collector, and ends as the source does: the old cache(). (A shared flow never ends, so a collector
     * that waits for the end would wait for good.) The work goes on when nobody waits for it any more.
     */
    fun <T> Flow<T>.cacheIn(scope: CoroutineScope): Flow<T> {
        val values = scope.async(start = CoroutineStart.LAZY) { toList() }

        return flow {
            values.start()
            emitAll(values.await().asFlow())
        }
    }

    /**
     * Maps each value to a flow, running up to [maxConcurrency] of them at once, and emits their values in the source order (the old
     * concatMapEager): a slow page holds the ones after it, not the reading of the ones before.
     */
    fun <T, R> Flow<T>.concatMapEager(maxConcurrency: Int, transform: suspend (T) -> Flow<R>): Flow<R> {
        return flow {
            coroutineScope {
                val queue = ArrayDeque<Deferred<List<R>>>()

                collect { item ->
                    if (queue.size >= maxConcurrency) {
                        queue.removeFirst().await().forEach { emit(it) }
                    }

                    queue.addLast(async { transform(item).toList() })
                }

                while (queue.isNotEmpty()) {
                    queue.removeFirst().await().forEach { emit(it) }
                }
            }
        }
    }
}
