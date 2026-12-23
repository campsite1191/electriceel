package com.campsite1191.cove.media.youtubeapi.videoinfo.V2

import java.util.concurrent.atomic.AtomicLong
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * K067TC3S, MqrcTLfOLKo: the run's first video loaded a new player itself, and nothing said whether the warm-up had run. Each run of
 * it is kept with how its steps ended, for the app's first video start.
 */
class WarmUpsTest {
    private val now = AtomicLong(1_000)

    @Before
    fun setUp() {
        WarmUps.resetForTesting()
        WarmUps.sClock = WarmUps.Clock { now.get() }
    }

    @After
    fun tearDown() {
        WarmUps.resetForTesting()
    }

    @Test
    fun aRunKeepsItsStepsAndHowTheyEnded() {
        val run = WarmUps.begin()
        val playerData = run.beginStep("player data")
        now.addAndGet(9_800)
        playerData.end("ready")
        val poToken = run.beginStep("poToken")
        now.addAndGet(700)
        poToken.end("got")
        run.end()

        val runs = WarmUps.snapshot()

        assertEquals(1, runs.size)
        assertEquals(1_000L, runs[0].startMs)
        assertEquals(11_500L, runs[0].endMs)
        assertEquals(2, runs[0].steps.size)
        assertEquals("player data", runs[0].steps[0].name)
        assertEquals(10_800L, runs[0].steps[0].endMs)
        assertEquals("ready", runs[0].steps[0].result)
        assertEquals("got", runs[0].steps[1].result)
    }

    /**
     * Looked at while it runs: what's still going says so
     */
    @Test
    fun aRunGoingOnIsOpen() {
        val run = WarmUps.begin()
        run.beginStep("player data")
        now.addAndGet(5_000)

        val snapshot = WarmUps.snapshot()[0]

        assertTrue(snapshot.isOpen)
        assertTrue(snapshot.steps[0].isOpen)
        assertNull(snapshot.steps[0].result)
        // A snapshot doesn't change with the run
        run.end()
        assertTrue(snapshot.isOpen)
        assertFalse(WarmUps.snapshot()[0].isOpen)
    }

    @Test
    fun aStepEndsOnce() {
        val run = WarmUps.begin()
        val step = run.beginStep("poToken")
        now.addAndGet(100)
        step.end("got")
        now.addAndGet(100)
        step.end("none")

        val ended = WarmUps.snapshot()[0].steps[0]

        assertEquals("got", ended.result)
        assertEquals(1_100L, ended.endMs)
    }

    @Test
    fun theLastRunsAreKept() {
        repeat(WarmUps.MAX_RUNS + 2) {
            now.addAndGet(1_000)
            WarmUps.begin().end()
        }

        val runs = WarmUps.snapshot()

        assertEquals(WarmUps.MAX_RUNS, runs.size)
        assertEquals(4_000L, runs[0].startMs)
    }

    /**
     * What a step ran is kept with it (see FetchStages#describeWarmUp)
     */
    @Test
    fun aStepKeepsWhatItRan() {
        val run = WarmUps.begin()
        run.beginStep("player data").end("ready", "player JS load (first of run) 19.3 s")
        run.beginStep("poToken").end("got")
        run.end()

        val steps = WarmUps.snapshot()[0].steps

        assertEquals("player JS load (first of run) 19.3 s", steps[0].detail)
        assertNull(steps[1].detail)
    }
}
