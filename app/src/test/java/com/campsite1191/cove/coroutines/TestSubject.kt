package com.campsite1191.cove.coroutines

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import java.util.concurrent.atomic.AtomicInteger

/**
 * The old PublishSubject: values pushed by the test reach its collector as it is on the thread they're pushed from, and it ends when
 * the test says so.
 */
class TestSubject<T> : Flow<T> {
    private val mChannel = Channel<T>(Channel.UNLIMITED)
    private val mCollectors = AtomicInteger()

    override suspend fun collect(collector: FlowCollector<T>) {
        mCollectors.incrementAndGet()

        try {
            for (value in mChannel) {
                collector.emit(value)
            }
        } finally {
            mCollectors.decrementAndGet()
        }
    }

    fun onNext(value: T) {
        mChannel.trySend(value)
    }

    fun onComplete() {
        mChannel.close()
    }

    fun onError(error: Throwable) {
        mChannel.close(error)
    }

    fun hasObservers(): Boolean = mCollectors.get() > 0
}
