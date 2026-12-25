package com.campsite1191.cove.playback.models.controllers

import org.junit.Assert.assertEquals
import org.junit.Test

class RetryBackoffTest {
    @Test
    fun eachWaitIsTwiceTheOneBeforeUpToTheLongest() {
        val backoff = RetryBackoff(1_000, 30_000)

        assertEquals(1_000L, backoff.next("a"))
        assertEquals(2_000L, backoff.next("a"))
        assertEquals(4_000L, backoff.next("a"))
        assertEquals(8_000L, backoff.next("a"))
        assertEquals(16_000L, backoff.next("a"))
        assertEquals(30_000L, backoff.next("a"))
        assertEquals(30_000L, backoff.next("a"))
        assertEquals(7, backoff.getCount("a"))
    }

    @Test
    fun anotherKeyStartsOver() {
        val backoff = RetryBackoff(1_000, 30_000)
        backoff.next("a")
        backoff.next("a")

        assertEquals(0, backoff.getCount("b"))
        assertEquals(1_000L, backoff.next("b"))
        assertEquals(0, backoff.getCount("a"))
    }

    @Test
    fun aResetStartsOver() {
        val backoff = RetryBackoff(2_000, 30_000)
        backoff.next("a")
        backoff.next("a")
        backoff.reset()

        assertEquals(2_000L, backoff.next("a"))
    }

    /**
     * Tried for hours: the shift doesn't overflow
     */
    @Test
    fun manyTriesStayAtTheLongest() {
        val backoff = RetryBackoff(1_000, 30_000)

        repeat(200) {
            backoff.next("a")
        }

        assertEquals(30_000L, backoff.next("a"))
    }
}
