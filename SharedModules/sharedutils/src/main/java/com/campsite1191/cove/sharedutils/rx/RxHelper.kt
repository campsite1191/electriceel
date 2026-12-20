package com.campsite1191.cove.sharedutils.rx

import android.util.Log
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.okhttp.RequestScope
import io.reactivex.Completable
import io.reactivex.Observable
import io.reactivex.ObservableEmitter
import io.reactivex.ObservableOnSubscribe
import io.reactivex.Scheduler
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.disposables.Disposable
import io.reactivex.exceptions.OnErrorNotImplementedException
import io.reactivex.exceptions.UndeliverableException
import io.reactivex.plugins.RxJavaPlugins
import io.reactivex.schedulers.Schedulers
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.Callable
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * <a href="https://medium.com/android-news/rxjava-schedulers-what-when-and-how-to-use-it-6cfc27293add">Info about schedulers</a>
 */
open class RxHelper {
    /**
     * Why a request on this thread gave nothing to read and from which host, as the requests' layer knows it (see
     * RetrofitHelper#takeFailureReason): an HTTP error or a refused connection. Null when the requests answered (an empty result is
     * one), or none was made. Taken once.
     */
    fun interface NoResultReason {
        fun take(): String?
    }

    companion object {
        private val TAG = RxHelper::class.java.simpleName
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

        private var sCachedScheduler: Scheduler? = null
        @Volatile
        private var sCachedExecutor: ThreadPoolExecutor? = null
        /**
         * Of the tasks the user waits on (see #fromCallableNow): a thread each, idle ones kept a minute
         */
        private var sNowScheduler: Scheduler? = null
        @Volatile
        private var sNowExecutor: ThreadPoolExecutor? = null

        private fun getCachedScheduler(): Scheduler {
            if (sCachedScheduler == null) {
                // OLD CODE
                // sCachedScheduler = Schedulers.from(Executors.newCachedThreadPool());
                val cores = Runtime.getRuntime().availableProcessors()
                val corePoolSize = Math.max(2, Math.min(4, cores))
                val maxPoolSize = Math.max(4, Math.min(8, cores * 2))

                // Bounded so maxPoolSize is actually reachable under load —
                // an unbounded queue starves pool growth entirely.
                val queueCapacity = corePoolSize * 4

                // A disposed task leaves the queue at once rather than holding its place until a thread takes it. One the full pool can't
                // take runs on an io thread, never on the caller's: that may be the main thread (see OverflowPolicy).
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
                sCachedScheduler = Schedulers.from(executor)
            }

            return sCachedScheduler!!
        }

        @JvmStatic
        @Synchronized
        private fun getNowScheduler(): Scheduler {
            if (sNowScheduler == null) {
                // As Executors.newCachedThreadPool: no queue, a thread for each task that finds none idle. Disposed, a task is cancelled as
                // the pool's are: its thread interrupted, its requests cancelled (see RequestScope).
                val executor = ThreadPoolExecutor(0, Int.MAX_VALUE, 60L, TimeUnit.SECONDS, SynchronousQueue<Runnable>())
                sNowExecutor = executor
                sNowScheduler = Schedulers.from(executor)
            }

            return sNowScheduler!!
        }

        /**
         * What the threads of the tasks are busy with right now, e.g. "pool 4 of 4 busy, 6 queued, 1 now": a task given to the pool waits
         * for one of its threads (see #getCachedScheduler), one the user waits on doesn't (see #fromCallableNow). Null before any task ran.
         */
        @JvmStatic
        @Synchronized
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
        @Suppress("SENSELESS_COMPARISON")
        fun disposeActions(vararg actions: Disposable?) {
            if (actions != null) {
                for (action in actions) {
                    if (isActionRunning(action)) {
                        action!!.dispose()
                    }
                }
            }
        }

        @JvmStatic
        fun disposeActions(actions: MutableList<Disposable?>?) {
            if (actions != null) {
                for (action in actions) {
                    if (isActionRunning(action)) {
                        action!!.dispose()
                    }
                }
                actions.clear()
            }
        }

        /**
         * NOTE: Don't use it to check that action in completed inside other action (scrollEnd bug).
         */
        @JvmStatic
        @Suppress("SENSELESS_COMPARISON")
        fun isAnyActionRunning(vararg actions: Disposable?): Boolean {
            if (actions != null) {
                for (action in actions) {
                    if (isActionRunning(action)) {
                        return true
                    }
                }
            }

            return false
        }

        /**
         * NOTE: Don't use it to check that action in completed inside other action (scrollEnd bug).
         */
        @JvmStatic
        fun isAnyActionRunning(actions: MutableList<Disposable?>?): Boolean {
            if (actions != null) {
                for (action in actions) {
                    if (isActionRunning(action)) {
                        return true
                    }
                }
            }

            return false
        }

        private fun isActionRunning(action: Disposable?): Boolean {
            return action != null && !action.isDisposed
        }

        @JvmStatic
        fun <T> execute(observable: Observable<T>, onResult: OnResult<T>?, onError: OnError?, onFinish: Runnable?): Disposable {
            val resultCallback: OnResult<T> = onResult ?: OnResult { }
            val errorCallback: OnError = onError ?: OnError { error ->
                Log.e(TAG, String.format("Execute error: %s", error?.message))
            }
            val finishCallback: Runnable = onFinish ?: Runnable { }

            return observable
                .subscribe(
                    { result -> resultCallback.onResult(result) },
                    { error -> errorCallback.onError(error) },
                    { finishCallback.run() }
                )
        }

        @JvmStatic
        fun <T> execute(observable: Observable<T>): Disposable {
            return execute(observable, null, null, null)
        }

        @JvmStatic
        fun <T> execute(observable: Observable<T>, onResult: OnResult<T>?, onError: OnError?): Disposable {
            return execute(observable, onResult, onError, null)
        }

        @JvmStatic
        fun <T> execute(observable: Observable<T>, onError: OnError?): Disposable {
            return execute(observable, null, onError, null)
        }

        @JvmStatic
        fun <T> execute(observable: Observable<T>, onFinish: Runnable?): Disposable {
            return execute(observable, null, null, onFinish)
        }

        @JvmStatic
        fun <T> execute(observable: Observable<T>, onError: OnError?, onFinish: Runnable?): Disposable {
            return execute(observable, null, onError, onFinish)
        }

        @JvmStatic
        fun startInterval(callback: Runnable, periodSec: Int): Disposable {
            return interval(periodSec.toLong(), TimeUnit.SECONDS)
                .subscribe(
                    { callback.run() },
                    { error -> Log.e(TAG, String.format("startInterval error: %s", error.message)) }
                )
        }

        @JvmStatic
        fun runAsync(callback: Runnable): Disposable {
            return Completable.fromRunnable(callback)
                .subscribeOn(Schedulers.io())
                .observeOn(Schedulers.io())
                .subscribe({ }, { error -> Log.e(TAG, error.message ?: "null") })
        }

        @JvmStatic
        fun runAsync(callback: Runnable, delayMs: Long): Disposable {
            return Completable.fromRunnable(callback)
                .delaySubscription(delayMs, TimeUnit.MILLISECONDS)
                .subscribeOn(Schedulers.io())
                .observeOn(Schedulers.io())
                .subscribe({ }, { error -> Log.e(TAG, error.message ?: "null") })
        }

        @JvmStatic
        fun runAsyncUser(callback: Runnable): Disposable {
            return runAsyncUser(callback, null, null)
        }

        @JvmStatic
        fun runAsyncUser(callback: Runnable, onFinish: Runnable?): Disposable {
            return runAsyncUser(callback, null, onFinish)
        }

        @JvmStatic
        fun runUser(callback: Runnable?): Disposable {
            return runAsyncUser({ }, null, callback)
        }

        @JvmStatic
        fun runAsyncUser(callback: Runnable, onError: OnError?, onFinish: Runnable?): Disposable {
            return Completable.fromRunnable(callback)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(
                    {
                        if (onFinish != null) {
                            onFinish.run()
                        }
                    },
                    { error ->
                        if (onError != null) {
                            onError.onError(error)
                        }
                    }
                )
        }

        @JvmStatic
        fun <T> runBlocking(observable: Observable<T>) {
            observable.blockingSubscribe()
        }

        /**
         * <a href="https://stackoverflow.com/questions/43525052/rxjava2-observable-take-throws-undeliverableexception">More info 1</a>
         * <a href="https://github.com/ReactiveX/RxJava/wiki/What's-different-in-2.0#error-handling">More info 2</a>
         */
        @JvmStatic
        fun setupGlobalErrorHandler() {
            RxJavaPlugins.setErrorHandler { e ->
                if (e is UndeliverableException) {
                    Log.e(TAG, String.format("Undeliverable exception received, not sure what to do", e.cause))
                    return@setErrorHandler
                }
                if (e is IllegalStateException &&
                    (e.cause is SocketException ||
                        e.cause is SocketTimeoutException ||
                        e.cause is UnknownHostException)) {
                    // network problems (no internet, failed to connect etc)
                    Log.e(TAG, String.format("Network error", e.cause))
                    return@setErrorHandler
                }
                if (e is IllegalStateException && e.cause == null) {
                    Log.e(TAG, "Seems that the user forgot to implement error handler", e)
                    return@setErrorHandler
                }
                if (e is IOException) {
                    // fine, irrelevant network problem or API that throws on cancellation
                    return@setErrorHandler
                }
                if (e is IllegalStateException && e.cause is IOException) {
                    // fine, irrelevant network problem or API that throws on cancellation
                    return@setErrorHandler
                }
                if (e is InterruptedException) {
                    // fine, some blocking code was interrupted by a dispose call
                    return@setErrorHandler
                }
                if (e is NullPointerException && Helpers.equals(e.stackTrace[0].className, "java.net.SocksSocketImpl")) {
                    // Proxy connection error?
                    // java.net.SocksSocketImpl.privilegedConnect (SocksSocketImpl.java:94)
                    return@setErrorHandler
                }
                if (e is NullPointerException || e is IllegalArgumentException) {
                    // that's likely a bug in the application
                    Thread.currentThread().uncaughtExceptionHandler
                        .uncaughtException(Thread.currentThread(), e)
                    return@setErrorHandler
                }
                if (e is IllegalStateException) {
                    // that's a bug in RxJava or in a custom operator
                    Thread.currentThread().uncaughtExceptionHandler
                        .uncaughtException(Thread.currentThread(), e)
                    return@setErrorHandler
                }
            }
        }

        @JvmStatic
        fun <T> create(source: ObservableOnSubscribe<T>): Observable<T> {
            // Of a task before on this pooled thread: a source that gives nothing says why of its own requests only (see NoResultReason)
            return setup(createCancellable(ObservableOnSubscribe<T> { emitter ->
                clearNoResultReason()
                source.subscribe(emitter)
            }))
        }

        @JvmStatic
        fun <T> createLong(source: ObservableOnSubscribe<T>): Observable<T> {
            return setupLong(createCancellable(source))
        }

        /**
         * Disposing cancels the requests the source makes (see RequestScope).
         * The interrupt of a dispose doesn't reach a request that waits on a connect: it holds the thread to the timeout.
         */
        private fun <T> createCancellable(source: ObservableOnSubscribe<T>): Observable<T> {
            return Observable.defer {
                val scope = RequestScope()
                Observable.create(wrapOnSubscribe(source, scope)).doOnDispose { scope.cancel() }
            }
        }

        @JvmStatic
        fun <T> fromCallable(callback: Callable<T?>): Observable<T> {
            // NOTE: In stock implementation Unhandled NPE crash will happen if callable returns null
            //return setup(Observable.fromCallable(callback));
            return fromNullable(callback)
        }

        /**
         * As {@link #fromCallable}, on a thread of its own: a task the user waits on (e.g. the formats of the video opened) doesn't queue
         * behind the pool's others. The pool takes 4 at a time on most devices and 16 more before it grows: a video opened as the app
         * started waited 7.4-13.4 s for one of its threads before its fetch began (CGHFJ3BZ).
         */
        @JvmStatic
        fun <T> fromCallableNow(callback: Callable<T?>): Observable<T> {
            return createCancellable(nullableSource(callback))
                .subscribeOn(getNowScheduler())
                .observeOn(AndroidSchedulers.mainThread())
        }

        private fun <T> fromMultiCallable(vararg callbacks: Callable<T>): Observable<T> {
            return fromMultiNullable(*callbacks)
        }

        @JvmStatic
        fun <T> fromIterable(source: Iterable<@JvmSuppressWildcards T>): Observable<T> {
            return setup(Observable.fromIterable(source))
        }

        @JvmStatic
        fun fromRunnable(callback: Runnable): Observable<Void> {
            return create(ObservableOnSubscribe<Void> { emitter ->
                callback.run()
                emitter.onComplete()
            })
        }

        private fun <T> fromNullable(callback: Callable<T?>): Observable<T> {
            return create(nullableSource(callback))
        }

        private fun <T> nullableSource(callback: Callable<T?>): ObservableOnSubscribe<T> {
            return ObservableOnSubscribe { emitter ->
                // Of a task before on this thread
                clearNoResultReason()
                val result = callback.call()

                if (result != null) {
                    emitter.onNext(result)
                    emitter.onComplete()
                } else {
                    val message = nullResultMessage(NULL_RESULT)
                    // Be aware of OnErrorNotImplementedException exception if error handler not implemented!
                    // Essential part to notify about problems. Don't remove!
                    onError(emitter, message)
                    Log.e(TAG, message)
                }
            }
        }

        private fun <T> fromMultiNullable(vararg callbacks: Callable<T>): Observable<T> {
            return create(ObservableOnSubscribe<T> { emitter ->
                var success = false
                // Of a task before on this thread
                clearNoResultReason()
                for (callback in callbacks) {
                    val result = callback.call()

                    if (result != null) {
                        emitter.onNext(result)
                        success = true
                    }
                }

                if (success) {
                    emitter.onComplete()
                } else {
                    // Be aware of OnErrorNotImplementedException exception if error handler not implemented!
                    // Essential part to notify about problems. Don't remove!
                    val message = nullResultMessage("fromMultiNullable result is null")
                    onError(emitter, message)
                    Log.e(TAG, message)
                }
            })
        }

        @JvmStatic
        fun interval(period: Long, unit: TimeUnit): Observable<Long> {
            return setupLong(Observable.interval(period, unit))
        }

        /**
         * Fix fall back on the global error handler.
         * <a href="https://stackoverflow.com/questions/44420422/crash-when-sending-exception-through-rxjava">More info</a><br/>
         * Be aware of {@link OnErrorNotImplementedException} exception if error handler not implemented inside subscribe clause!
         */
        @JvmStatic
        fun <T> onError(emitter: ObservableEmitter<T>, msg: String) {
            emitter.tryOnError(IllegalStateException(msg))
        }

        /**
         * Short running tasks <br/>
         * https://stackoverflow.com/questions/33370339/what-is-the-difference-between-schedulers-io-and-schedulers-computation
         */
        private fun <T> setup(observable: Observable<T>): Observable<T> {
            // NOTE: Schedulers.io() reuses blocked threads in RxJava 2
            // https://github.com/ReactiveX/RxJava/issues/6542
            return observable
                .subscribeOn(getCachedScheduler())
                .observeOn(AndroidSchedulers.mainThread())
        }

        /**
         * Long running tasks <br/>
         * https://stackoverflow.com/questions/33370339/what-is-the-difference-between-schedulers-io-and-schedulers-computation
         */
        private fun <T> setupLong(observable: Observable<T>): Observable<T> {
            // NOTE: Schedulers.io() reuses blocked threads in RxJava 2
            // https://github.com/ReactiveX/RxJava/issues/6542
            // fix blocking (e.g. SponsorBlock not responding)
            return observable
                .subscribeOn(Schedulers.newThread())
                .observeOn(AndroidSchedulers.mainThread())
        }

        /**
         * Catch errors thrown after Observer is disposed.
         * Such errors cannot be caught anywhere else.
         */
        private fun <T> wrapOnSubscribe(source: ObservableOnSubscribe<T>, scope: RequestScope): ObservableOnSubscribe<T> {
            return ObservableOnSubscribe { emitter ->
                val previous = scope.enter()

                try {
                    source.subscribe(emitter)
                } catch (e: Exception) {
                    // Catch errors thrown after Observer is disposed.
                    // Such errors cannot be caught anywhere else.
                    if (emitter.isDisposed) {
                        // InterruptedIOException - Thread interrupted. Thread died!!
                        // UnknownHostException: Unable to resolve host (DNS error) Thread died?
                        // Don't rethrow!!! These exceptions cannot be caught inside RxJava!!! Thread died!!!
                        e.printStackTrace()
                    } else {
                        throw e
                    }
                } finally {
                    scope.exit(previous)
                }
            }
        }
    }
}
