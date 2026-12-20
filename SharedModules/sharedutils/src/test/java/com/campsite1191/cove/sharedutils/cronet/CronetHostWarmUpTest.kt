package com.campsite1191.cove.sharedutils.cronet

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * A server's name is warmed up on Cronet's engine once in a while, not at each asking: a video's formats fetched ahead and its start
 * a moment later ask for the same one
 */
class CronetHostWarmUpTest {
    @Before
    fun setUp() {
        CronetHostWarmUp.resetForTesting()
    }

    @Test
    fun aNameWarmedUpIsntAgainForAWhile() {
        assertTrue(CronetHostWarmUp.isDue(HOST, 1_000L))
        assertFalse(CronetHostWarmUp.isDue(HOST, 1_000L + CronetHostWarmUp.AGAIN_MS - 1))
        // Another name is its own
        assertTrue(CronetHostWarmUp.isDue("rr2---sn-b.googlevideo.com", 2_000L))
        assertTrue(CronetHostWarmUp.isDue(HOST, 1_000L + CronetHostWarmUp.AGAIN_MS))
    }

    @Test
    fun nothingIsWarmedUpWithNoEngineOrName() {
        // No engine made in a test: never throws
        CronetHostWarmUp.warmUp(HOST)
        CronetHostWarmUp.warmUp(null)
        assertTrue(CronetHostWarmUp.isDue(HOST, 1_000L))
    }

    private companion object {
        private const val HOST = "rr1---sn-a.googlevideo.com"
    }
}
