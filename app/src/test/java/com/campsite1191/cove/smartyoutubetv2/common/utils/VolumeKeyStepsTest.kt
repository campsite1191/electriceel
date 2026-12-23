package com.campsite1191.cove.util

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Each volume key press (e.g. D-pad up/down mapped to the volume) changes the stream's volume, in the key's direction (see
 * Utils#toStreamVolume). Rounded to the stream's steps by the last volume set, the first press and each one after a change of
 * direction stayed on the same step. Rounded by the stream's volume alone, a press on a stream of 40 to 80 steps could go the other way.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VolumeKeyStepsTest {
    companion object {
        private val STEP_COUNTS = intArrayOf(15, 25, 40, 60, 64, 70, 100)
    }

    @Test
    fun eachPressMovesOneStepInItsDirection() {
        for (max in STEP_COUNTS) {
            for (volume in 0..max) {
                val up = Utils.toStreamVolume(max, volume, true)
                val down = Utils.toStreamVolume(max, volume, false)

                assertEquals("max $max, up from $volume", minOf(volume + 1, max), up)
                assertEquals("max $max, down from $volume", maxOf(volume - 1, 0), down)
            }
        }
    }

    @Test
    fun noDeadOrWrongWayPressesWhateverTheOrder() {
        val random = Random(42)

        for (max in STEP_COUNTS) {
            for (start in 0..max) {
                for (run in 0 until 20) {
                    var volume = start

                    for (press in 0 until 12) {
                        val isUp = random.nextBoolean()
                        val newVolume = Utils.toStreamVolume(max, volume, isUp)
                        val isAtEdge = if (isUp) volume == max else volume == 0
                        val where = "max $max, " + (if (isUp) "up" else "down") + " from $volume"

                        if (isAtEdge) {
                            assertEquals(where, volume, newVolume)
                        } else {
                            assertTrue("$where went to $newVolume", if (isUp) newVolume > volume else newVolume < volume)
                        }

                        volume = newVolume
                    }
                }
            }
        }
    }

    /**
     * A stream of more than 100 steps moves 1% of its range, as the other volume settings do, not a single step
     */
    @Test
    fun aStreamOfMoreThan100StepsMovesOnePercent() {
        assertEquals(52, Utils.toStreamVolume(200, 50, true))
        assertEquals(48, Utils.toStreamVolume(200, 50, false))
        assertEquals(52, Utils.toStreamVolume(150, 50, true))
        assertEquals(48, Utils.toStreamVolume(150, 50, false))
        assertEquals(150, Utils.toStreamVolume(150, 149, true))
        assertEquals(0, Utils.toStreamVolume(150, 1, false))
    }
}
