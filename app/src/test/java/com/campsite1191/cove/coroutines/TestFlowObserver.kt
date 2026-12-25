package com.campsite1191.cove.coroutines

import kotlinx.coroutines.flow.Flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/**
 * The old TestObserver: collects the flow as it runs (see TestFlows.subscribe) and checks what it got.
 */
class TestFlowObserver<T>(flow: Flow<T>) {
    private val mValues = ArrayList<T>()
    private var errorValue: Throwable? = null
    private var mCompleted = false

    init {
        TestFlows.subscribe(
            flow,
            { value -> mValues.add(value) },
            { error -> errorValue = error },
            { mCompleted = true }
        )
    }

    fun values(): List<T> = mValues

    fun errors(): List<Throwable> = if (errorValue != null) listOf(errorValue!!) else emptyList()

    fun assertComplete() {
        assertTrue("The flow didn't end", mCompleted)
    }

    fun assertNoValues() {
        assertTrue("Values: $mValues", mValues.isEmpty())
    }

    fun assertNoErrors() {
        assertTrue("Error: ${errorValue}", errorValue == null)
    }

    fun assertError(error: Throwable) {
        // As TestObserver did: the same kind of error with the same message, not the same instance
        assertEquals(error.javaClass, errorValue?.javaClass)
        assertEquals(error.message, errorValue?.message)
    }
}
