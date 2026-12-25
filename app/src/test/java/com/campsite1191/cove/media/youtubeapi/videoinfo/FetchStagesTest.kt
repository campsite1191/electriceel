package com.campsite1191.cove.media.youtubeapi.videoinfo

import com.campsite1191.cove.media.youtubeapi.videoinfo.FetchStages.Stage
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicLong
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class FetchStagesTest {
    private val mNow = AtomicLong(1_000)

    @Before
    fun setUp() {
        FetchStages.resetForTesting { mNow.get() }
    }

    @After
    fun tearDown() {
        FetchStages.resetForTesting(null)
    }

    @Test
    fun nestsTheStagesOfAFetch() {
        val fetch = FetchStages.open("video")
        val attempt = FetchStages.begin("TV attempt")
        mNow.addAndGet(10L)
        FetchStages.time("poToken", "TV") { mNow.addAndGet(600L) }
        FetchStages.time("request", null) { mNow.addAndGet(250L) }
        attempt.end("ok")
        FetchStages.time("decipher", null) { mNow.addAndGet(70L) }
        fetch.end(null)
        FetchStages.close()

        val stages = FetchStages.take("video")

        assertEquals(5, stages.size)
        assertStage(stages[0], "fetch", 0, 1_000L, 1_930L)
        assertStage(stages[1], "TV attempt", 1, 1_000L, 1_860L)
        assertEquals("ok", stages[1].detail)
        assertStage(stages[2], "poToken", 2, 1_010L, 1_610L)
        assertEquals("TV", stages[2].detail)
        assertStage(stages[3], "request", 2, 1_610L, 1_860L)
        assertStage(stages[4], "decipher", 1, 1_860L, 1_930L)
    }

    @Test
    fun recordsNothingWithNoFetchOpen() {
        // Run elsewhere (e.g. a poToken's refresh): none of a fetch's
        assertEquals(1_600L, FetchStages.time("poToken", "TV") { mNow.addAndGet(600L) })
        FetchStages.mark("cached", null)

        FetchStages.open("video").end(null)
        FetchStages.close()
        FetchStages.time("request", null) { mNow.addAndGet(250L) }

        val stages = FetchStages.take("video")

        assertEquals(1, stages.size)
        assertEquals("fetch", stages[0].name)
    }

    @Test
    fun takingForgetsTheStages() {
        FetchStages.open("video").end(null)
        FetchStages.close()

        assertEquals(1, FetchStages.take("video").size)
        assertTrue(FetchStages.take("video").isEmpty())
        assertTrue(FetchStages.take(null).isEmpty())
    }

    @Test
    fun aThrowingStageEndsWithItsException() {
        FetchStages.open("video")

        try {
            FetchStages.time("request", null) { throw IllegalStateException("no network") }
            fail()
        } catch (e: IllegalStateException) {
            // thrown on
        }

        // The depth is back to the fetch's stages
        FetchStages.mark("cached", null)
        FetchStages.close()

        val stages = FetchStages.take("video")

        assertEquals(2, stages.size)
        assertEquals("IllegalStateException", stages[0].detail)
        assertEquals(1, stages[0].depth)
        assertEquals(1, stages[1].depth)
        assertNull(stages[1].detail)
    }

    @Test
    fun aStageEndedTwiceIsRecordedOnce() {
        FetchStages.open("video")
        val span = FetchStages.begin("lock wait")
        span.end("warm-up")
        span.end(null)
        FetchStages.close()

        val stages = FetchStages.take("video")

        assertEquals(1, stages.size)
        assertEquals("warm-up", stages[0].detail)
    }

    @Test
    fun eachThreadHasItsOwnFetch() {
        FetchStages.open("video")

        val other = Thread {
            // Not part of this thread's fetch, and none is open on the other
            FetchStages.mark("cached", null)
        }
        other.start()
        other.join()

        FetchStages.mark("sign-in", null)
        FetchStages.close()

        val stages = FetchStages.take("video")

        assertEquals(1, stages.size)
        assertEquals("sign-in", stages[0].name)
    }

    @Test
    fun keepsTheLastVideosAndCapsTheStages() {
        for (i in 0..FetchStages.MAX_VIDEOS) {
            FetchStages.open("video$i").end(null)
            FetchStages.close()
        }

        assertTrue(FetchStages.take("video0").isEmpty())
        assertEquals(1, FetchStages.take("video" + FetchStages.MAX_VIDEOS).size)

        FetchStages.open("video")

        for (i in 0 until FetchStages.MAX_STAGES + 5) {
            FetchStages.mark("cached", null)
        }

        FetchStages.close()

        assertEquals(FetchStages.MAX_STAGES, FetchStages.take("video").size)
    }

    /**
     * A fetch that hasn't ended: what it's at, the stages still going too, without forgetting them
     */
    @Test
    fun peekingShowsTheStagesStillGoing() {
        FetchStages.open("video")
        FetchStages.mark("sign-in", null)
        val attempt = FetchStages.begin("TV attempt")
        mNow.addAndGet(10L)
        FetchStages.begin("poToken") // hangs

        val stages = FetchStages.peek("video")

        assertEquals(4, stages.size)
        assertEquals("fetch", stages[0].name)
        assertTrue(stages[0].isOpen)
        assertEquals("sign-in", stages[1].name)
        assertFalse(stages[1].isOpen)
        assertEquals("TV attempt", stages[2].name)
        assertTrue(stages[2].isOpen)
        assertEquals("poToken", stages[3].name)
        assertEquals(2, stages[3].depth)
        assertEquals(1_010L, stages[3].startMs)
        assertTrue(stages[3].isOpen)
        // Not forgotten
        assertEquals(4, FetchStages.peek("video").size)
        assertTrue(FetchStages.peek("other").isEmpty())

        attempt.end("ok")
        FetchStages.close()

        // Closed, none is still going: the ones that ended are kept
        for (stage in FetchStages.peek("video")) {
            assertFalse(stage.name, stage.isOpen)
        }

        assertEquals(2, FetchStages.take("video").size)
    }

    /**
     * Started ahead by the fetch on another thread: the fetch's stages, nested where it was forked, marked ahead
     */
    @Test
    fun aForkRecordsForTheFetchOnAnotherThread() {
        FetchStages.open("video")
        val fork = FetchStages.fork()

        val ahead = Thread {
            fork.run {
                FetchStages.time("poToken", "TV") {
                    FetchStages.time("request", null) { mNow.addAndGet(100L) }
                    mNow.addAndGet(500L)
                }
            }
        }
        ahead.start()
        ahead.join()

        FetchStages.time("sign-in", null) { mNow.addAndGet(200L) }
        FetchStages.close()

        val stages = FetchStages.take("video")

        assertEquals(3, stages.size)
        assertStage(stages[0], "poToken", 1, 1_000L, 1_600L)
        assertEquals("TV, ahead", stages[0].detail)
        assertStage(stages[1], "request", 2, 1_000L, 1_100L)
        assertEquals("ahead", stages[1].detail)
        assertStage(stages[2], "sign-in", 1, 1_600L, 1_800L)
        assertNull(stages[2].detail)
    }

    @Test
    fun aForkWithNoFetchJustRuns() {
        val fork = FetchStages.fork()

        assertEquals(1_600L, fork.run { FetchStages.time("poToken", "TV") { mNow.addAndGet(600L) } })

        FetchStages.open("video").end(null)
        FetchStages.close()

        assertEquals(1, FetchStages.take("video").size)
    }

    /**
     * A thread with a fetch of its own runs a fork of another one's: its own stages stay its own
     */
    @Test
    fun aForkKeepsTheFetchOfTheThreadItRunsOn() {
        FetchStages.open("video")
        val fork = FetchStages.fork()
        FetchStages.close()

        FetchStages.open("other")
        fork.run {
            FetchStages.mark("poToken", null)
            null
        }
        FetchStages.mark("sign-in", null)
        FetchStages.close()

        assertEquals("poToken", FetchStages.take("video")[0].name)
        val other = FetchStages.take("other")
        assertEquals(1, other.size)
        assertEquals("sign-in", other[0].name)
        assertNull(other[0].detail)
    }

    @Test
    fun peekingShowsTheForkedStagesStillGoing() {
        FetchStages.open("video")
        val fork = FetchStages.fork()
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)

        val ahead = Thread {
            fork.run {
                FetchStages.time("poToken", "TV") {
                    started.countDown()
                    try {
                        release.await()
                    } catch (e: InterruptedException) {
                        throw IllegalStateException(e)
                    }
                    null
                }
            }
        }
        ahead.start()
        started.await()

        val stages = FetchStages.peek("video")

        assertEquals(2, stages.size)
        assertEquals("poToken", stages[1].name)
        assertEquals(1, stages[1].depth)
        assertTrue(stages[1].isOpen)

        release.countDown()
        ahead.join()
        FetchStages.close()

        assertFalse(FetchStages.take("video")[0].isOpen)
    }

    /**
     * WFPW879H's first start: its attempt waited 11.4 s for the player the warm-up was getting. What the warm-up did meanwhile is shown
     * under the wait, cut to it.
     */
    @Test
    fun aWaitForTheWarmUpShowsWhatTheWarmUpDidMeanwhile() {
        runWarmUp()

        // Opened while the warm-up ran: its clock went on meanwhile
        mNow.set(1_100L)
        FetchStages.open("4-jgd_sKlFo")
        val attempt = FetchStages.begin("TV attempt")
        val lockWait = FetchStages.begin("lock wait")
        mNow.set(10_250L)
        lockWait.end(FetchStages.WARM_UP)
        attempt.end("ok")
        FetchStages.close()

        val stages = FetchStages.take("4-jgd_sKlFo")

        assertEquals(5, stages.size)
        assertStage(stages[0], "TV attempt", 1, 1_100L, 10_250L)
        assertStage(stages[1], "lock wait", 2, 1_100L, 10_250L)
        assertStage(stages[2], "player JS load", 3, 1_100L, 10_200L)
        assertEquals("first of run, warm-up", stages[2].detail)
        assertStage(stages[3], "player download", 4, 1_100L, 10_000L)
        assertEquals("warm-up", stages[3].detail)
        assertStage(stages[4], "V8 start", 4, 10_000L, 10_200L)
    }

    /**
     * Its decipher run ahead and its attempt waited for the same player: the warm-up's stages are shown under the first wait that ends
     */
    @Test
    fun theWarmUpsStagesAreShownOnceForAVideo() {
        runWarmUp()

        mNow.set(1_100L)
        FetchStages.open("video")
        val fork = FetchStages.fork()
        val lockWait = FetchStages.begin("lock wait")
        fork.run {
            val aheadWait = FetchStages.begin("lock wait")
            mNow.set(10_250L)
            aheadWait.end(FetchStages.WARM_UP)
            null
        }
        lockWait.end(FetchStages.WARM_UP)
        FetchStages.close()

        val stages = FetchStages.take("video")

        assertEquals(5, stages.size)
        assertEquals("warm-up, ahead", stages[0].detail)
        assertEquals("warm-up", stages[1].detail)
        assertEquals("first of run, warm-up, ahead", stages[2].detail)
        assertEquals("V8 start", stages[4].name)
    }

    /**
     * Another fetch held the lock (or nothing did): the warm-up's stages aren't its
     */
    @Test
    fun aWaitForSomethingElseShowsNoneOfTheWarmUp() {
        runWarmUp()

        mNow.set(1_100L)
        FetchStages.open("video")
        val lockWait = FetchStages.begin("lock wait")
        mNow.set(10_250L)
        lockWait.end(null)
        FetchStages.close()

        assertEquals(1, FetchStages.take("video").size)
    }

    /**
     * Still running when the wait ended (e.g. the n-function's load past the player's lock): shown up to the wait's end
     */
    @Test
    fun aWarmUpStageStillRunningIsShownUpToTheWaitsEnd() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val warmUp = Thread {
            FetchStages.runWarmUp {
                FetchStages.time("n-function load", "cache") {
                    started.countDown()
                    try {
                        release.await()
                    } catch (e: InterruptedException) {
                        throw IllegalStateException(e)
                    }
                    null
                }
            }
        }
        warmUp.start()
        started.await()

        mNow.set(1_500L)
        FetchStages.open("video")
        FetchStages.time("decipher", FetchStages.WARM_UP) { mNow.addAndGet(1_300L) }
        FetchStages.close()
        release.countDown()
        warmUp.join()

        val stages = FetchStages.take("video")

        assertEquals(2, stages.size)
        assertStage(stages[1], "n-function load", 2, 1_500L, 2_800L)
        assertEquals("warm-up", stages[1].detail)
    }

    /**
     * The warm-up's lock wait in its player JS, while it runs that step itself: it waited for another holder, not for itself
     */
    @Test
    fun theWarmUpsOwnStagesDontWaitForIt() {
        FetchStages.runWarmUp {
            val lockWait = FetchStages.begin("lock wait")
            mNow.addAndGet(300L)
            lockWait.end(FetchStages.WARM_UP)
            FetchStages.time("player JS check", "cache, " + FetchStages.WARM_UP) { mNow.addAndGet(100L) }
        }

        // Opened as the warm-up started
        mNow.set(1_000L)
        FetchStages.open("video")
        val lockWait = FetchStages.begin("lock wait")
        mNow.set(1_400L)
        lockWait.end(FetchStages.WARM_UP)
        FetchStages.close()

        val stages = FetchStages.take("video")

        assertEquals(3, stages.size)
        assertStage(stages[1], "lock wait", 2, 1_000L, 1_300L)
        assertEquals("warm-up", stages[1].detail)
        assertEquals("cache, warm-up", stages[2].detail)
    }

    /**
     * A fetch hung in a wait for the warm-up (C4JB8CZX: given up after 13.5 s in the player JS lock): peeked, the wait says what it
     * waits for, and the warm-up's stages so far are under it, the one it's still in too
     */
    @Test
    fun aWaitStillGoingShowsItsHolderAndTheWarmUpSoFar() {
        val inV8 = CountDownLatch(1)
        val release = CountDownLatch(1)
        val warmUp = Thread {
            FetchStages.runWarmUp {
                FetchStages.time("player JS load", null) {
                    FetchStages.time("player download", null) { mNow.addAndGet(9_000L) }
                    FetchStages.time("V8 start", null) {
                        inV8.countDown()
                        try {
                            release.await()
                        } catch (e: InterruptedException) {
                            throw IllegalStateException(e)
                        }
                        null
                    }
                }
            }
        }
        warmUp.start()
        inV8.await()

        FetchStages.open("video")
        val lockWait = FetchStages.begin("lock wait")
        lockWait.describe(FetchStages.WARM_UP)

        val stages = FetchStages.peek("video")

        release.countDown()
        warmUp.join()
        FetchStages.close()

        assertEquals(5, stages.size)
        assertEquals("lock wait", stages[1].name)
        assertTrue(stages[1].isOpen)
        assertEquals("warm-up", stages[1].detail)
        // The warm-up's, nested under the wait from its start, the one still running open
        assertEquals("player JS load", stages[2].name)
        assertEquals(2, stages[2].depth)
        assertTrue(stages[2].isOpen)
        assertEquals("player download", stages[3].name)
        assertEquals(3, stages[3].depth)
        assertEquals("warm-up", stages[3].detail)
        assertEquals("V8 start", stages[4].name)
        assertTrue(stages[4].isOpen)
    }

    /**
     * Described as waiting for something else: none of the warm-up's stages
     */
    @Test
    fun aWaitStillGoingForSomethingElseShowsNoneOfTheWarmUp() {
        runWarmUp()

        FetchStages.open("video")
        FetchStages.begin("lock wait").describe("fetch abc")

        val stages = FetchStages.peek("video")
        FetchStages.close()

        assertEquals(2, stages.size)
        assertEquals("fetch abc", stages[1].detail)
    }

    /**
     * Its player JS load from 1 s to 10.2 s: 9 s downloading, 0.2 s starting V8
     */
    private fun runWarmUp() {
        FetchStages.runWarmUp {
            FetchStages.time("player JS load", "first of run") {
                FetchStages.time("player download", null) { mNow.addAndGet(9_000L) }
                FetchStages.time("V8 start", null) { mNow.addAndGet(200L) }
            }
        }
    }

    /**
     * YNM4W0VE: a run's player data took 17 s again, 11 min after the run before had preprocessed the player, and only a fetch that
     * waited for it would have said why. A step tells what it ran, by itself.
     */
    @Test
    fun aWarmUpStepTellsTheStagesItRan() {
        FetchStages.runWarmUp {
            FetchStages.time("translation languages", null) { mNow.addAndGet(2_000L) }
            val before = FetchStages.countWarmUpStages()
            val load = FetchStages.begin("player JS load")
            FetchStages.time("player download", null) { mNow.addAndGet(1_100L) }
            FetchStages.time("player preprocess", "912 KB") { mNow.addAndGet(12_900L) }
            FetchStages.time("n-function load", "preprocessed") { mNow.addAndGet(300L) }
            load.end("first of run")

            assertEquals(
                "player JS load (first of run) 14.3 s, player download 1.1 s, player preprocess (912 KB) 12.9 s, " +
                    "n-function load (preprocessed) 0.3 s",
                FetchStages.describeWarmUp(before)
            )
        }
    }

    /**
     * Nothing ran (e.g. the player was loaded already): nothing to tell
     */
    @Test
    fun aWarmUpStepThatRanNothingTellsNothing() {
        FetchStages.runWarmUp {
            FetchStages.time("player JS load", "first of run") { mNow.addAndGet(100L) }
            val before = FetchStages.countWarmUpStages()

            assertNull(FetchStages.describeWarmUp(before))
        }
    }

    @Test
    fun aWarmUpStepTellsItsFirstStagesOnly() {
        FetchStages.runWarmUp {
            for (i in 0 until FetchStages.MAX_DESCRIBED_STAGES + 2) {
                FetchStages.time("stage", null) { mNow.addAndGet(100L) }
            }

            assertTrue(FetchStages.describeWarmUp(0)!!.endsWith(", 2 more"))
        }
    }

    private companion object {
        private fun assertStage(stage: Stage, name: String, depth: Int, startMs: Long, endMs: Long) {
            assertEquals(name, stage.name)
            assertEquals(depth, stage.depth)
            assertEquals(startMs, stage.startMs)
            assertEquals(endMs, stage.endMs)
        }
    }
}
