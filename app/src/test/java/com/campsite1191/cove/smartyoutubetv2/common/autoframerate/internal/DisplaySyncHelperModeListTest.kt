package com.campsite1191.cove.playback.autoframerate.internal

import android.app.Activity
import android.content.Context
import android.view.Window
import android.view.WindowManager
import com.campsite1191.cove.playback.autoframerate.internal.DisplayHolder.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Modes the display doesn't list (any more), and switches it lists but doesn't make
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class DisplaySyncHelperModeListTest {
    private lateinit var uhdHelper: FakeUhdHelper
    private lateinit var helper: TestHelper
    private lateinit var window: Window
    private val events = ArrayList<String>()

    @Before
    fun setUp() {
        uhdHelper = FakeUhdHelper(RuntimeEnvironment.getApplication())
        helper = TestHelper(RuntimeEnvironment.getApplication(), uhdHelper)
        helper.updateDoubleRefreshRateEnabled(false)
        helper.updateListener(object : DisplaySyncHelper.AutoFrameRateListener {
            override fun onModeStart(newMode: Mode, seamless: Boolean) {
                events.add("start " + newMode.modeId)
            }

            override fun onModeError(newMode: Mode?) {
                events.add("error")
            }

            override fun onModeCancel(reason: String) {
                events.add("cancel $reason")
            }

            override fun onModeEnd(reported: Boolean) {
                events.add(if (reported) "end" else "end false")
            }
        })
        window = Robolectric.buildActivity(Activity::class.java).setup().get().window
    }

    /**
     * The original mode is found again by its size and rate when the display gave its modes other ids (e.g. the HDMI link made again)
     */
    @Test
    fun theOriginalModeIsFoundAgainByItsSizeAndRate() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.saveOriginalState()

        // Id 1 is another mode now, and the original one is id 7
        val fhd60 = Mode(1, 1920, 1080, 60f)
        val uhd60 = Mode(7, 3840, 2160, 60f)
        uhdHelper.set(UHD_24, fhd60, uhd60, UHD_24)

        helper.restoreOriginalState(window)

        assertEquals(7, uhdHelper.requestedModeId)
        assertEquals("start 7", events[0])
    }

    @Test
    fun anOriginalModeNoLongerListedIsntAskedFor() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.saveOriginalState()
        uhdHelper.set(UHD_24, UHD_24, UHD_50)

        helper.restoreOriginalState(window)

        assertEquals(0, uhdHelper.requestedModeId)
        assertEquals("cancel original 3840x2160@60 not listed", events[0])
    }

    /**
     * With the double refresh rate off on a display that switches seamlessly (HDMI QMS), a 30 fps video at 30 Hz stays there: it went to
     * 60 Hz, the next one back to 30 Hz, and so on, each start held for a switch it didn't need
     */
    @Test
    fun theVideosRateStaysWhenTheDisplayIsInIt() {
        uhdHelper.allSeamless = true
        uhdHelper.set(UHD_30, UHD_60, UHD_30)

        helper.syncDisplayMode(window, 3840, 30f)

        assertNotEquals(UHD_60.modeId, uhdHelper.requestedModeId)
        assertFalse(events.toString(), events.contains("start " + UHD_60.modeId))
    }

    /**
     * 59.94 fps falls back to 29.97 Hz before 30, with the double refresh rate off as on: it had no 29.97 Hz, and played on 30 Hz
     */
    @Test
    fun ntsc60FallsBackToNtsc30() {
        val uhd2997 = Mode(5, 3840, 2160, UhdHelper.NTSC_30)
        val uhd30 = Mode(6, 3840, 2160, 30f)
        uhdHelper.set(uhd30, uhd30, uhd2997)

        helper.syncDisplayMode(window, 3840, UhdHelper.NTSC_60)

        assertEquals(5, uhdHelper.requestedModeId)
    }

    /**
     * 24.975 and 49.95 fps (NTSC 25 and 50) have their modes, as with the double refresh rate on: with it off they had none
     */
    @Test
    fun ntsc25And50HaveTheirModes() {
        val uhd2497 = Mode(5, 3840, 2160, UhdHelper.NTSC_25)
        val uhd4994 = Mode(6, 3840, 2160, UhdHelper.NTSC_50)
        uhdHelper.set(UHD_60, UHD_60, UHD_50, uhd2497, uhd4994)

        helper.syncDisplayMode(window, 3840, UhdHelper.NTSC_25)
        assertEquals(5, uhdHelper.requestedModeId)

        uhdHelper.requestedModeId = 0
        helper.syncDisplayMode(window, 3840, UhdHelper.NTSC_50)
        assertEquals(6, uhdHelper.requestedModeId)

        helper.updateDoubleRefreshRateEnabled(true)
        uhdHelper.requestedModeId = 0
        helper.syncDisplayMode(window, 3840, UhdHelper.NTSC_50)
        assertEquals(6, uhdHelper.requestedModeId)
    }

    /**
     * "Skip 24 fps" plays a 24 fps video in the original mode: after a 25 fps video it stayed at 50 Hz
     */
    @Test
    fun skip24PlaysInTheOriginalMode() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24, UHD_50)
        helper.saveOriginalState()
        helper.updateSkip24RateEnabled(true)
        uhdHelper.set(UHD_50, UHD_60, UHD_24, UHD_50) // the previous video's 25 fps

        helper.syncDisplayMode(window, 3840, 24f)

        assertEquals(1, uhdHelper.requestedModeId)
    }

    /**
     * Turned on during a 24 fps video at 24 Hz: back to the original mode, not kept at 24 Hz
     */
    @Test
    fun skip24TurnedOnAt24HzGoesBackToTheOriginalMode() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.saveOriginalState()
        uhdHelper.set(UHD_24, UHD_60, UHD_24)
        helper.updateSkip24RateEnabled(true)

        helper.syncDisplayMode(window, 3840, 24f)

        assertEquals(1, uhdHelper.requestedModeId)
    }

    /**
     * A mode refused before any switch, as the display doesn't list it any more, is said so: not a failed switch
     */
    @Test
    fun aModeNoLongerListedIsSaidSo() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.syncDisplayMode(window, 3840, 24f)
        uhdHelper.set(UHD_60, UHD_60)

        helper.onModeChanged(null)

        assertEquals("cancel 3840x2160@24 not listed", events[1])
        assertEquals(2, events.size) // no end: cancelled
    }

    /**
     * A mode the display lists but didn't switch to twice is skipped: the video plays in the mode the display is in
     */
    @Test
    fun aModeTheDisplayDidntSwitchToTwiceIsSkipped() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)

        repeat(DisplaySyncHelper.FAILED_SWITCHES_TO_SKIP) {
            assertTrue(helper.syncDisplayMode(window, 3840, 24f))
            helper.onModeChanged(null) // timed out, still at 60 Hz
        }

        events.clear()
        uhdHelper.requestedModeId = 0

        helper.syncDisplayMode(window, 3840, 24f)

        assertEquals(0, uhdHelper.requestedModeId)
        assertEquals("cancel no mode for 24 fps (60 Hz; failed: 3840x2160@24)", events[0])
    }

    /**
     * Once, it's tried again: a display may miss one
     */
    @Test
    fun aModeTheDisplayDidntSwitchToOnceIsTriedAgain() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.syncDisplayMode(window, 3840, 24f)
        helper.onModeChanged(null)
        uhdHelper.requestedModeId = 0

        helper.syncDisplayMode(window, 3840, 24f)

        assertEquals(2, uhdHelper.requestedModeId)
    }

    /**
     * A switch made but not reported (timed out in the mode asked for) isn't a failed one
     */
    @Test
    fun aSwitchMadeButNotReportedIsntCounted() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)

        repeat(DisplaySyncHelper.FAILED_SWITCHES_TO_SKIP) {
            uhdHelper.current = UHD_60
            helper.syncDisplayMode(window, 3840, 24f)
            uhdHelper.current = UHD_24
            helper.onModeChanged(null)
        }

        uhdHelper.current = UHD_60
        uhdHelper.requestedModeId = 0
        helper.syncDisplayMode(window, 3840, 24f)

        assertEquals(2, uhdHelper.requestedModeId)
    }

    /**
     * Other modes (e.g. another TV) forget the failed switches
     */
    @Test
    fun otherModesForgetTheFailedSwitches() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)

        repeat(DisplaySyncHelper.FAILED_SWITCHES_TO_SKIP) {
            helper.syncDisplayMode(window, 3840, 24f)
            helper.onModeChanged(null)
        }

        uhdHelper.set(UHD_60, UHD_60, UHD_24, UHD_50)
        uhdHelper.requestedModeId = 0
        helper.syncDisplayMode(window, 3840, 24f)

        assertEquals(2, uhdHelper.requestedModeId)
    }

    /**
     * The player opened again while the display is still going back from the last video's mode: that mode isn't saved as the original
     */
    @Test
    fun theLastModeSwitchedToIsntSavedAsTheOriginal() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.saveOriginalState()
        helper.syncDisplayMode(window, 3840, 24f)
        uhdHelper.current = UHD_24
        helper.onModeChanged(UHD_24)
        helper.onDisplayGoingBack()

        helper.saveOriginalState()

        assertEquals(UHD_60, helper.originalMode)
    }

    /**
     * The player left during the switch, before the display reported it (the switch called off, see cancelPendingSwitch), and opened
     * again while the display was in it: it isn't saved as the original. It was, and each video's restore went back to it.
     */
    @Test
    fun aModeLeftDuringItsSwitchIsntSavedAsTheOriginal() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.saveOriginalState()
        helper.syncDisplayMode(window, 3840, 24f)
        helper.cancelPendingSwitch() // the player left: no report
        helper.onDisplayGoingBack()
        uhdHelper.current = UHD_24 // made all the same, on its way back

        helper.saveOriginalState()

        assertEquals(UHD_60, helper.originalMode)
    }

    /**
     * The video's mode made by the system, with no switch asked for (e.g. for the surface's frame rate, seamless on HDMI QMS): the window
     * asks for it, as for a switch, and it isn't saved as the original after
     */
    @Test
    fun aModeTheSystemMadeIsAskedForAndIsntSavedAsTheOriginal() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.saveOriginalState()
        uhdHelper.current = UHD_24 // the system's switch

        helper.syncDisplayMode(window, 3840, 24f)

        assertEquals(UHD_24.modeId, window.attributes.preferredDisplayModeId)
        assertEquals("cancel 3840x2160@24 matches 24 fps", events[0])

        helper.onDisplayGoingBack()
        helper.saveOriginalState()

        assertEquals(UHD_60, helper.originalMode)
    }

    /**
     * In the original mode the window asks for none, as before: the display stays the system's to choose
     */
    @Test
    fun theOriginalModeKeptIsntAskedFor() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.saveOriginalState()

        helper.syncDisplayMode(window, 3840, 60f)

        assertEquals(0, window.attributes.preferredDisplayModeId)
    }

    /**
     * The doubled rate skipped, the mode the display is in shows the frames evenly: told as kept, with the mode skipped. It was "no mode
     * for 24 fps".
     */
    @Test
    fun aMatchingModeKeptForASkippedOneIsToldAsKept() {
        val uhd48 = Mode(5, 3840, 2160, 48f)
        helper.updateDoubleRefreshRateEnabled(true)
        uhdHelper.set(UHD_60, UHD_60, UHD_24, uhd48)

        repeat(DisplaySyncHelper.FAILED_SWITCHES_TO_SKIP) {
            helper.syncDisplayMode(window, 3840, 24f)
            helper.onModeChanged(null) // timed out, still at 60 Hz
        }

        uhdHelper.current = UHD_24
        events.clear()

        helper.syncDisplayMode(window, 3840, 24f)

        assertEquals("cancel 3840x2160@24 matches 24 fps (failed: 3840x2160@48)", events[0])
    }

    /**
     * Another mode (e.g. the user's new default) is saved
     */
    @Test
    fun anotherModeIsSavedAsTheOriginal() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24, UHD_50)
        helper.saveOriginalState()
        helper.syncDisplayMode(window, 3840, 24f)
        uhdHelper.current = UHD_24
        helper.onModeChanged(UHD_24)
        uhdHelper.current = UHD_50

        helper.saveOriginalState()

        assertEquals(UHD_50, helper.originalMode)
    }

    @Test
    fun aRestoreIsNeededInAnotherModeOnly() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.saveOriginalState()

        assertFalse(helper.isRestoreNeeded())

        uhdHelper.current = UHD_24

        assertTrue(helper.isRestoreNeeded())
    }

    /**
     * A switch away in progress (e.g. the video left before it), cancelled by the restore of the mode the display is still in, is told:
     * what waits for it waited for the timeout
     */
    @Test
    fun aSwitchCancelledByTheRestoreIsTold() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.saveOriginalState()
        helper.syncDisplayMode(window, 3840, 24f)

        helper.restoreOriginalState(window)

        assertEquals("cancel in original mode", events[events.size - 1])
    }

    @Test
    fun aRestoreWithNothingInProgressTellsNothing() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.saveOriginalState()

        helper.restoreOriginalState(window)

        assertTrue(events.isEmpty())
    }

    /**
     * A read of no modes (it failed, e.g. during an HDMI renegotiation) isn't other modes: the failed switches are kept
     */
    @Test
    fun aFailedReadOfTheModesKeepsTheFailedSwitches() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)

        repeat(DisplaySyncHelper.FAILED_SWITCHES_TO_SKIP) {
            helper.syncDisplayMode(window, 3840, 24f)
            helper.onModeChanged(null)
        }

        uhdHelper.set(UHD_60)
        helper.syncDisplayMode(window, 3840, 24f)

        events.clear()
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        uhdHelper.requestedModeId = 0
        helper.syncDisplayMode(window, 3840, 24f)

        assertEquals(0, uhdHelper.requestedModeId)
        assertEquals("cancel no mode for 24 fps (60 Hz; failed: 3840x2160@24)", events[0])
    }

    /**
     * Not switched while the player wasn't shown (e.g. Home with background playback): not the display's refusal, tried again
     */
    @Test
    fun aSwitchNotMadeWithThePlayerHiddenIsntCounted() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        uhdHelper.shown = false

        repeat(DisplaySyncHelper.FAILED_SWITCHES_TO_SKIP) {
            helper.syncDisplayMode(window, 3840, 24f)
            helper.onModeChanged(null)
        }

        uhdHelper.shown = true
        uhdHelper.requestedModeId = 0
        helper.syncDisplayMode(window, 3840, 24f)

        assertEquals(2, uhdHelper.requestedModeId)
    }

    /**
     * A switch back to the original mode not made isn't counted: the mode stays for the videos that need it
     */
    @Test
    fun aFailedSwitchBackToTheOriginalIsntCounted() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.saveOriginalState()
        uhdHelper.current = UHD_24

        repeat(DisplaySyncHelper.FAILED_SWITCHES_TO_SKIP) {
            helper.restoreOriginalState(window)
            helper.onModeChanged(null) // timed out, still at 24 Hz
        }

        uhdHelper.requestedModeId = 0
        helper.syncDisplayMode(window, 3840, 60f)

        assertEquals(1, uhdHelper.requestedModeId)
    }

    /**
     * The display in a mode listed twice that's the original's size and rate: the window asks for the mode it's in, not the original's
     * id (a needless switch to the other)
     */
    @Test
    fun aRestoreInTheOriginalsTwinKeepsTheModeItsIn() {
        val uhd60Twin = Mode(5, 3840, 2160, 60f)
        uhdHelper.set(UHD_60, UHD_60, uhd60Twin, UHD_24)
        helper.saveOriginalState()
        uhdHelper.current = uhd60Twin
        val params = window.attributes
        params.preferredDisplayModeId = UHD_24.modeId
        window.attributes = params

        helper.restoreOriginalState(window)

        assertEquals(5, window.attributes.preferredDisplayModeId)
    }

    /**
     * Not made with the player hidden: no switch, not a failure (no pause, no "Failed" on the overlay)
     */
    @Test
    fun aSwitchNotMadeWithThePlayerHiddenIsToldAsNoSwitch() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        uhdHelper.shown = false
        helper.syncDisplayMode(window, 3840, 24f)
        events.clear()

        helper.onModeChanged(null)

        assertEquals(listOf("cancel player hidden"), events)
    }

    /**
     * A switch back to the original mode not made: no switch, not a failure
     */
    @Test
    fun aSwitchBackToTheOriginalNotMadeIsToldAsNoSwitch() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.saveOriginalState()
        uhdHelper.current = UHD_24
        helper.restoreOriginalState(window)
        events.clear()

        helper.onModeChanged(null)

        assertEquals(listOf("cancel original mode not made"), events)
    }

    /**
     * Found made once the wait timed out: an end not reported
     */
    @Test
    fun aSwitchFoundMadeAtTheTimeoutIsntReported() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.syncDisplayMode(window, 3840, 24f)
        uhdHelper.current = UHD_24
        events.clear()

        helper.onModeChanged(null)

        assertEquals(listOf("end false"), events)
    }

    /**
     * Without the double refresh rate, 30 fps is played at 30 Hz as before: the 60 Hz the display is in doesn't go first
     */
    @Test
    fun thirtyFpsSwitchesToThirtyHzWithoutTheDoubleRate() {
        uhdHelper.set(UHD_60, UHD_60, UHD_30)

        assertTrue(helper.syncDisplayMode(window, 3840, 30f))

        assertEquals(4, uhdHelper.requestedModeId)
    }

    /**
     * Kept only as the video's mode is skipped: told so, and the window isn't pointed back to the mode the display reports. Told as
     * kept, as it shows the frames evenly (30 fps on 60 Hz): it was "no mode for 30 fps".
     */
    @Test
    fun aModeKeptAsTheVideosIsSkippedLeavesTheWindow() {
        uhdHelper.set(UHD_60, UHD_60, UHD_30)

        repeat(DisplaySyncHelper.FAILED_SWITCHES_TO_SKIP) {
            helper.syncDisplayMode(window, 3840, 30f)
            helper.onModeChanged(null) // timed out, still at 60 Hz
        }

        events.clear()
        uhdHelper.requestedModeId = 0
        // The window still asks for the mode (the fake display switches nothing)
        val params = window.attributes
        params.preferredDisplayModeId = UHD_30.modeId
        window.attributes = params

        helper.syncDisplayMode(window, 3840, 30f)

        assertEquals(0, uhdHelper.requestedModeId)
        assertEquals(UHD_30.modeId, window.attributes.preferredDisplayModeId)
        assertEquals(listOf("cancel 3840x2160@60 matches 30 fps (failed: 3840x2160@30)"), events)
    }

    /**
     * Once the switch back to the original had its time, the display in the last video's mode is there for another reason: saved
     */
    @Test
    fun theLastModeSwitchedToIsSavedOnceTheSwitchBackHadItsTime() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.saveOriginalState()
        helper.syncDisplayMode(window, 3840, 24f)
        uhdHelper.current = UHD_24
        helper.onModeChanged(UHD_24)
        helper.restoreOriginalState(window)

        helper.nowMs += DisplaySyncHelper.RESTORE_GUARD_MS - 1
        helper.saveOriginalState()
        assertEquals(UHD_60, helper.originalMode)

        helper.nowMs += 1
        helper.saveOriginalState()
        assertEquals(UHD_24, helper.originalMode)
    }

    /**
     * The player left, the display going back by itself (no restore asked): once it had its time, the mode it's in is saved
     */
    @Test
    fun theLastModeSwitchedToIsSavedOnceThePlayerLeftLongAgo() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.saveOriginalState()
        helper.syncDisplayMode(window, 3840, 24f)
        uhdHelper.current = UHD_24
        helper.onModeChanged(UHD_24)
        helper.onDisplayGoingBack()

        helper.nowMs += DisplaySyncHelper.RESTORE_GUARD_MS
        helper.saveOriginalState()

        assertEquals(UHD_24, helper.originalMode)
    }

    /**
     * A restore asked long ago doesn't end the wait for the display going back after the player left now
     */
    @Test
    fun aRestoreLongAgoDoesntEndTheWaitForTheDisplayGoingBack() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        helper.saveOriginalState()
        helper.syncDisplayMode(window, 3840, 24f)
        uhdHelper.current = UHD_24
        helper.onModeChanged(UHD_24)
        helper.restoreOriginalState(window) // not made: the next video plays at 24 Hz, no switch

        helper.nowMs += 10 * DisplaySyncHelper.RESTORE_GUARD_MS
        helper.onDisplayGoingBack()
        helper.saveOriginalState()

        assertEquals(UHD_60, helper.originalMode)
    }

    /**
     * Kept as the video's mode is skipped, with the window asking for another mode (e.g. the previous video's): pointed back to the
     * mode the display is in
     */
    @Test
    fun aModeKeptAsTheVideosIsSkippedTakesBackAnotherModeOnTheWindow() {
        uhdHelper.set(UHD_60, UHD_60, UHD_30, UHD_24)

        repeat(DisplaySyncHelper.FAILED_SWITCHES_TO_SKIP) {
            helper.syncDisplayMode(window, 3840, 30f)
            helper.onModeChanged(null)
        }

        setWindowMode(UHD_24.modeId)

        helper.syncDisplayMode(window, 3840, 30f)

        assertEquals(UHD_60.modeId, window.attributes.preferredDisplayModeId)
    }

    /**
     * No mode for the video, with the window asking for another mode (e.g. the previous video's): pointed back to the mode the display
     * is in
     */
    @Test
    fun noModeForTheVideoTakesBackAnotherModeOnTheWindow() {
        uhdHelper.set(UHD_60, UHD_60, UHD_24)
        setWindowMode(UHD_24.modeId)

        helper.syncDisplayMode(window, 3840, 50f)

        assertEquals(UHD_60.modeId, window.attributes.preferredDisplayModeId)
    }

    /**
     * With the double refresh rate on, 23.976 fps is switched to 47.952 Hz from the 23.976 Hz the display is in (e.g. kept from the
     * video before): it stayed in it, as it showed the frames as evenly
     */
    @Test
    fun theDoubleRateIsSwitchedToFromTheSingleRateTheDisplayIsIn() {
        val uhd47 = Mode(5, 3840, 2160, 48_000f / 1_001f)
        val uhd23 = Mode(6, 3840, 2160, 24_000f / 1_001f)
        uhdHelper.set(uhd23, UHD_60, uhd47, uhd23)
        helper.updateDoubleRefreshRateEnabled(true)

        helper.syncDisplayMode(window, 3840, 24_000f / 1_001f)

        assertEquals(uhd47.modeId, uhdHelper.requestedModeId)
    }

    /**
     * A refresh rate the user skips isn't switched to: the next rate the display has for the video is, as if it didn't have it (e.g.
     * 23.976 Hz for 23.976 fps with 24 Hz skipped)
     */
    @Test
    fun aSkippedRefreshRateGivesWayToTheNextRate() {
        val uhd23 = Mode(6, 3840, 2160, 24_000f / 1_001f)
        uhdHelper.set(UHD_60, UHD_60, UHD_24, uhd23)
        helper.updateSkippedRefreshRates(listOf(24_000))

        helper.syncDisplayMode(window, 3840, 24f)

        assertEquals(uhd23.modeId, uhdHelper.requestedModeId)
    }

    /**
     * With the double refresh rate on, a doubled rate skipped gives way to the single rate: 23.976 fps with 47.952 Hz skipped is played
     * at 23.976 Hz. Before 48 Hz too, which doesn't show the frames evenly (see DisplaySyncHelper#findCloserMode).
     */
    @Test
    fun aSkippedDoubleRateGivesWayToTheSingleRate() {
        val uhd47 = Mode(5, 3840, 2160, 48_000f / 1_001f)
        val uhd48 = Mode(7, 3840, 2160, 48f)
        val uhd23 = Mode(6, 3840, 2160, 24_000f / 1_001f)
        uhdHelper.set(UHD_60, UHD_60, uhd47, uhd23)
        helper.updateDoubleRefreshRateEnabled(true)
        helper.updateSkippedRefreshRates(listOf(47_952))

        assertEquals(uhd23, helper.getTargetMode(3840, 24_000f / 1_001f))
        assertEquals(uhd47, helper.getTargetMode(3840, 24_000f / 1_001f, false))

        uhdHelper.set(UHD_60, UHD_60, uhd47, uhd48, uhd23)

        assertEquals(uhd23, helper.getTargetMode(3840, 24_000f / 1_001f))
    }

    /**
     * With no rate left for the video but one skipped, there's no mode for it: the one it would have without the rates skipped is told
     * apart (see AutoFrameRateController#getRefreshRateSkipped)
     */
    @Test
    fun noRateLeftButASkippedOneIsNoModeForTheVideo() {
        val uhd48 = Mode(5, 3840, 2160, 48_000f / 1_001f)
        uhdHelper.set(UHD_60, UHD_60, uhd48)
        helper.updateDoubleRefreshRateEnabled(true)
        helper.updateSkippedRefreshRates(listOf(47_952))

        assertNull(helper.getTargetMode(3840, 24_000f / 1_001f))
        assertEquals(uhd48, helper.getTargetMode(3840, 24_000f / 1_001f, false))
    }

    /**
     * The display in a rate skipped (e.g. its original mode) isn't kept in it for a video either
     */
    @Test
    fun theModeTheDisplayIsInIsntKeptAtASkippedRate() {
        uhdHelper.set(UHD_24, UHD_60, UHD_24)
        helper.updateSkippedRefreshRates(listOf(24_000))

        assertEquals(UHD_60, helper.getTargetMode(3840, 24f))
    }

    private fun setWindowMode(modeId: Int) {
        val params = window.attributes
        params.preferredDisplayModeId = modeId
        window.attributes = params
    }

    private class TestHelper(context: Context, private val fakeUhdHelper: UhdHelper) : DisplaySyncHelper(context) {
        var nowMs = 1_000L

        override val uhdHelperValue: UhdHelper get() = fakeUhdHelper

        override val timeMs: Long get() = nowMs
    }

    /**
     * The display: its modes and the one it's in. Records the mode asked for, and switches nothing.
     */
    private class FakeUhdHelper(context: Context) : UhdHelper(context) {
        var modes: Array<Mode> = emptyArray()
        var current: Mode? = null
        var requestedModeId = 0
        var shown = true

        /**
         * As Android 12+ with seamless rates (HDMI QMS): every mode
         */
        var allSeamless = false

        fun set(current: Mode, vararg modes: Mode) {
            this.current = current
            this.modes = arrayOf(*modes)
        }

        override val supportedModes: Array<Mode>
            get() = modes.clone()

        override val currentModeValue: Mode? get() = current

        override fun setPreferredDisplayModeId(targetWindow: Window, modeId: Int, allowOverlayDisplay: Boolean) {
            requestedModeId = modeId
        }

        /**
         * As Android 12+ without seamless rates (no HDMI QMS): the mode the display is in only (nothing to switch)
         */
        override val seamlessSwitchTest: (Mode) -> Boolean
            get() {
                val current = current
                return { target ->
                    target != null && (allSeamless || (current != null && target.modeId == current.modeId))
                }
            }

        override fun isSwitchPending(window: Window?, modeId: Int): Boolean = false

        override fun cancelPendingSwitch() {
        }

        override fun isTargetWindowShown(): Boolean = shown
    }

    private companion object {
        private val UHD_60 = Mode(1, 3840, 2160, 60f)
        private val UHD_24 = Mode(2, 3840, 2160, 24f)
        private val UHD_50 = Mode(3, 3840, 2160, 50f)
        private val UHD_30 = Mode(4, 3840, 2160, 30f)
    }
}
