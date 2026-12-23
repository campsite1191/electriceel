package com.campsite1191.cove.playback.exoplayer.other

import androidx.media3.common.text.Cue
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * One track's cues put in the middle at the bottom (see SubtitleManager.Lane), and a second track's put under the first's (see
 * StyledCaptions#withUnder)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SubtitleLaneTest {
    /**
     * The second track's events send the first's cues again: the repeated lines fix taken twice cut the line out of itself
     */
    @Test
    fun theSameCuesAgain_showTheSameLines() {
        val lane = SubtitleManager.Lane()
        val line = listOf(Cue.Builder().setText("I thought that carrying a giant").build())

        assertEquals(listOf("I thought that carrying a giant"), textsOf(lane.align(line)))
        assertEquals(listOf("I thought that carrying a giant"), textsOf(lane.align(line)))
    }

    /**
     * TTML's automatic captions: the line before, then the new one under it
     */
    @Test
    fun rollingLines_againShowTheNewLine() {
        val lane = SubtitleManager.Lane()
        lane.align(listOf(Cue.Builder().setText("so we went\nto the shop").build()))
        val next = listOf(Cue.Builder().setText("to the shop\nand bought bread").build())

        assertEquals(listOf("and bought bread"), textsOf(lane.align(next)))
        assertEquals(listOf("and bought bread"), textsOf(lane.align(next)))
    }

    @Test
    fun reset_takesTheCuesAsNew() {
        val lane = SubtitleManager.Lane()
        lane.align(listOf(Cue.Builder().setText("so we went\nto the shop").build()))
        lane.reset()

        assertEquals(
            listOf("to the shop\nand bought bread"),
            textsOf(lane.align(listOf(Cue.Builder().setText("to the shop\nand bought bread").build())))
        )
    }

    @Test
    fun under_goesUnderTheBottomOne() {
        val top = Cue.Builder().setText("Hello Stonehenge!").setLine(0.14f, Cue.LINE_TYPE_FRACTION).setLineAnchor(Cue.ANCHOR_TYPE_START).build()
        val placed = listOf(top, Cue.Builder().setText("and that's actually part of the problem.").build())
        val result = StyledCaptions.withUnder(placed, listOf(Cue.Builder().setText("und das ist eigentlich Teil des Problems.").build()))

        assertEquals(2, result.size)
        assertEquals(top, result[0])
        assertEquals("and that's actually part of the problem.\nund das ist eigentlich Teil des Problems.", result[1].text.toString())
    }

    @Test
    fun under_aloneAtTheBottom_withOnlyOneAtTheTop() {
        val top = Cue.Builder().setText("Hello Stonehenge!").setLine(0.14f, Cue.LINE_TYPE_FRACTION).setLineAnchor(Cue.ANCHOR_TYPE_START).build()
        val result = StyledCaptions.withUnder(listOf(top), listOf(Cue.Builder().setText("Hallo Stonehenge!").build()))

        assertEquals(2, result.size)
        assertEquals(top, result[0])
        assertEquals("Hallo Stonehenge!", result[1].text.toString())
        assertEquals(Cue.DIMEN_UNSET, result[1].line, 0f)
    }

    @Test
    fun nothingUnder_leavesThemAsPlaced() {
        val placed = listOf(Cue.Builder().setText("And it was.").build())

        assertEquals(placed, StyledCaptions.withUnder(placed, emptyList()))
    }

    private fun textsOf(cues: List<Cue>): List<String> = cues.map { it.text.toString() }
}
