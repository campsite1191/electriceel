package com.campsite1191.cove.playback.models.controllers

import android.app.Activity
import android.content.Intent
import androidx.core.view.isNotEmpty
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.di.AutoFrameRateHelperEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.autoframerate.AutoFrameRateHelper
import com.campsite1191.cove.playback.autoframerate.ModeSyncManager
import com.campsite1191.cove.playback.autoframerate.internal.DisplayHolder.Mode
import com.campsite1191.cove.playback.autoframerate.internal.DisplaySyncHelper
import com.campsite1191.cove.playback.autoframerate.internal.UhdHelper
import com.campsite1191.cove.playback.exoplayer.other.FrameRateMeter
import com.campsite1191.cove.playback.exoplayer.selector.ExoFormatItem
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.PlaybackView
import java.lang.reflect.Proxy
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AutoFrameRateControllerTest {
    private val playWhenReady = ArrayList<Boolean>()
    private val showOverlay = ArrayList<Boolean>()
    private var savedPauseMs = 0
    private var savedAfrEnabled = false
    private var savedKeepMode = false
    private var savedDoubleRate = false
    private var savedVideoOff = false
    private var savedFpsCorrection = false
    private var videoFormat: FormatItem? = null
    private var video: Video? = null

    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        savedPauseMs = getPlayerData().afrPauseMs
        savedAfrEnabled = getPlayerData().isAfrEnabled
        savedKeepMode = getPlayerData().isAfrKeepModeEnabled
        savedDoubleRate = getPlayerData().isDoubleRefreshRateEnabled
        savedVideoOff = getPlayerData().isVideoOff
        savedFpsCorrection = getPlayerData().isAfrFpsCorrectionEnabled
        getPlayerData().setAfrPauseMs(0)
    }

    @After
    fun tearDown() {
        getPlayerData().setAfrPauseMs(savedPauseMs)
        getPlayerData().setAfrEnabled(savedAfrEnabled)
        getPlayerData().setAfrKeepModeEnabled(savedKeepMode)
        getPlayerData().setAfrKeepModeMinRate(0)
        getPlayerData().setAfrSkipFrameRate(48_000, false)
        getPlayerData().setAfrSkipFrameRate(60_000, false)
        getPlayerData().setAfrSkipRefreshRate(60_000, false)
        getPlayerData().setAfrSkipRefreshRate(30_000, false)
        getPlayerData().setDoubleRefreshRateEnabled(savedDoubleRate)
        getPlayerData().setVideoOff(savedVideoOff)
        getPlayerData().setAfrFpsCorrectionEnabled(savedFpsCorrection)
        ModeSyncManager.instance().clearKeptMode()
        setOriginalMode(null)
        AutoFrameRateHelper.resetForTesting() // a display read (see aSkippedRefreshRateIsToldAsTheRefreshRate) isn't left to the next tests
        Utils.mainHandler.removeCallbacksAndMessages(null)
        FrameRateMeter.setOnMeasured(null) // set by onInit
    }

    @Test
    fun aModeSwitchHoldsThePlaybackUntilTheDisplayReportsIt() {
        val controller = TestController(true)

        controller.onModeStart(MODE_50HZ, false)

        assertEquals(listOf(false), playWhenReady)

        controller.onModeEnd(true)

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * The engine restarted during the hold (e.g. the quality changed): the reloaded video plays, as before the hold
     */
    @Test
    fun aVideoReloadedDuringTheHoldPlays() {
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)
        controller.getStateController().setPlayEnabled(false) // the player's pause event, from the hold

        controller.onEngineReleased()

        assertTrue(controller.getStateController().isPlayEnabled())
    }

    /**
     * The engine restarted during the AFR pause: the reloaded video plays, as before the pause
     */
    @Test
    fun aVideoReloadedDuringThePausePlays() {
        getPlayerData().setAfrPauseMs(3_000)
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)
        controller.getStateController().setPlayEnabled(false)

        controller.onEngineReleased()
        controller.getStateController().restorePlayState() // the reload's, while blocked
        playWhenReady.clear()
        controller.onVideoLoaded(null)

        assertEquals(listOf(true), playWhenReady)
    }

    /**
     * Paused then: it comes back paused with the controls, as a load shows them for a paused video. Without them: the load skipped them
     * for the pause, and the AFR restored the play state only.
     */
    @Test
    fun aPausedVideoReloadedDuringThePauseShowsTheControls() {
        getPlayerData().setAfrPauseMs(3_000)
        val controller = TestController(false)
        controller.onModeStart(MODE_50HZ, false)

        controller.onEngineReleased()
        controller.getStateController().restorePlayState() // the reload's, while blocked
        playWhenReady.clear()
        controller.onVideoLoaded(null)

        assertEquals(listOf(false), playWhenReady)
        assertEquals(listOf(true), showOverlay)
    }

    /**
     * The player's pause event for the AFR's own pause, as the video loaded again during the hold: not the user's. Taken as it, the
     * play state restored once the hold let go paused the video and showed the controls, and the AFR played it on under them.
     */
    @Test
    fun theAfrsOwnPauseDuringAReloadDoesntShowTheControls() {
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)
        controller.getStateController().restorePlayState() // the reload's, while held
        controller.getStateController().onPause() // the player's, for the hold's setPlayWhenReady(false)
        playWhenReady.clear()

        controller.onModeEnd(true)

        assertFalse(showOverlay.toString(), showOverlay.contains(true))
        assertFalse(playWhenReady.toString(), playWhenReady.contains(false))
        assertTrue(playWhenReady.toString(), playWhenReady.contains(true))
    }

    /**
     * The player left within half a second of a load: the AFR isn't applied for a window going away
     */
    @Test
    fun theAfrIsntAppliedAfterThePlayerLeft() {
        val controller = TestController(true)
        controller.modeSwitchComing = true
        controller.onVideoLoaded(null)

        controller.onEngineReleased()
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)

        assertEquals(0, controller.afrApplied)
    }

    /**
     * Paused at load for a switch that never starts (e.g. the format not known): played on after a while all the same
     */
    @Test
    fun aPauseAtLoadForASwitchThatNeverStartsEnds() {
        getPlayerData().setAfrPauseMs(3_000)
        val controller = TestController(true)
        controller.modeSwitchComing = true
        controller.skipApply = true
        controller.onVideoLoaded(null)
        playWhenReady.clear()

        ShadowLooper.idleMainLooper(6, TimeUnit.SECONDS)

        assertEquals(listOf(true), playWhenReady)
    }

    /**
     * Whether or not the switch in progress is known as asked for (a restore that went no further forgot it, see restoreAfr): its late
     * report ended the next video's hold
     */
    @Test
    fun aSwitchInProgressIsntWaitedForByTheNextVideo() {
        val controller = TestController(true)
        controller.switchesCancelled = 0

        controller.onNewVideo(null)

        assertEquals(1, controller.switchesCancelled)
    }

    /**
     * A display that reports after the hold's timeout reports all the same: held for the whole timeout again
     */
    @Test
    fun aLateReportWaitsTheWholeTimeoutAgain() {
        val controller = TestController(true)

        switchUnreported(controller)

        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)
        controller.onModeEnd(true) // after the hold
        playWhenReady.clear()
        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)

        assertEquals(listOf(false), playWhenReady)
    }

    /**
     * A switch found made once the wait timed out (DBRPJG76: none reported) isn't a report: still held for less
     */
    @Test
    fun aSwitchFoundMadeAtTheTimeoutIsntAReport() {
        val controller = TestController(true)

        switchUnreported(controller)

        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)
        controller.onModeEnd(false) // the timeout, 15 s on
        playWhenReady.clear()
        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * The player shown again (back from Home, out of PIP) in another mode than the video's: held for the switch Android makes for it
     */
    @Test
    fun aPlayerShownInAnotherModeIsHeldForTheSwitch() {
        val controller = TestController(true)
        controller.onVideoLoaded(null)
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)
        playWhenReady.clear()
        controller.videoModeMissing = true

        controller.onPlayerShown()
        controller.onPlayerShown() // e.g. out of PIP and resumed

        assertEquals(listOf(false), playWhenReady)

        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * Shown in the video's mode (e.g. after a dialog): nothing
     */
    @Test
    fun aPlayerShownInTheVideosModeIsLeftAlone() {
        val controller = TestController(true)
        controller.onVideoLoaded(null)
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)
        playWhenReady.clear()

        controller.onPlayerShown()

        assertEquals(emptyList<Boolean>(), playWhenReady)
    }

    /**
     * Shown before the next video loaded: its format isn't known yet, and the previous video's mode isn't asked for
     */
    @Test
    fun aPlayerShownBeforeTheVideoLoadedIsLeftAlone() {
        val controller = TestController(true)
        controller.onVideoLoaded(null)
        controller.onNewVideo(null)
        playWhenReady.clear()
        controller.videoModeMissing = true

        controller.onPlayerShown()

        assertEquals(emptyList<Boolean>(), playWhenReady)
    }

    @Test
    fun theHoldEndsWhenTheDisplayNeverReportsTheSwitch() {
        val controller = TestController(true)

        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * A display that didn't report the last switches (DBRPJG76: 12 holds of 5.5 s, none reported): the hold lasts as long as the stall
     * it's for, not the whole timeout
     */
    @Test
    fun aDisplayThatNeverReportsIsWaitedForLess() {
        val controller = TestController(true)

        switchUnreported(controller)

        playWhenReady.clear()
        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * A hold left to time out with the player hidden (e.g. Home pressed during it) isn't a switch the display didn't report: Android
     * doesn't switch the display for a hidden player. The holds after weren't cut short.
     */
    @Test
    fun aHoldTimedOutWithThePlayerHiddenIsntCounted() {
        val controller = TestController(true)

        for (i in 0 until AutoFrameRateController.UNCONFIRMED_SWITCHES) {
            controller.onModeStart(MODE_50HZ, false)
            controller.playerShown = false
            ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)
            controller.playerShown = true
            controller.onModeEnd(false) // not counted at the switch's end either
        }

        playWhenReady.clear()
        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)

        assertEquals(listOf(false), playWhenReady)
    }

    /**
     * Reported again: the whole timeout again for the next one
     */
    @Test
    fun aReportedSwitchWaitsTheWholeTimeoutAgain() {
        val controller = TestController(true)

        switchUnreported(controller)

        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)
        playWhenReady.clear()
        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)

        assertEquals(listOf(false), playWhenReady)
    }

    /**
     * With a pause chosen by the user, a video loaded for which the display will switch doesn't play till the switch: it played up to
     * half a second (till the AFR was applied), lost to the switch
     */
    @Test
    fun thePauseChosenByTheUserStopsTheVideoAsItLoads() {
        getPlayerData().setAfrPauseMs(1_500)
        val controller = TestController(true)
        controller.modeSwitchComing = true

        controller.onVideoLoaded(null)

        assertEquals(listOf(false), playWhenReady)

        // The switch, its pause, and the video plays on
        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(1_500, TimeUnit.MILLISECONDS)

        assertEquals(listOf(false, false, true), playWhenReady)
    }

    /**
     * The switch foreseen at load isn't made when the AFR is applied (here: the test's player has no video, so the AFR is skipped):
     * the video stopped at load plays on, not stopped for good
     */
    @Test
    fun theVideoStoppedForASwitchNotMadePlaysOn() {
        getPlayerData().setAfrPauseMs(1_500)
        val controller = TestController(true)
        controller.modeSwitchComing = true

        controller.onVideoLoaded(null)
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * The AFR pause "Automatic": held till the display reports the switch, then a moment more for the TV
     */
    @Test
    fun theAutomaticPauseWaitsForTheReportThenTheMargin() {
        getPlayerData().setAfrPauseMs(PlayerData.AFR_PAUSE_AUTO)
        val controller = TestController(true)

        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)
        ShadowLooper.idleMainLooper(AutoFrameRateController.AUTO_PAUSE_MARGIN_MS - 1, TimeUnit.MILLISECONDS)

        assertEquals(listOf(false), playWhenReady)

        ShadowLooper.idleMainLooper(1, TimeUnit.MILLISECONDS)

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * The pause list: "Never", "Automatic", then the times
     */
    @Test
    fun automaticIsListedUnderNever() {
        val playerData = getPlayerData()
        playerData.setAfrPauseMs(PlayerData.AFR_PAUSE_AUTO)

        val list = AutoFrameRateController.createAutoFrameRatePauseCategory(RuntimeEnvironment.getApplication(), playerData)

        assertEquals("Never", list.options!![0].getTitle().toString())
        assertEquals("Automatic", list.options!![1].getTitle().toString())
        assertTrue(list.options!![1].isSelected())
        assertEquals("0.25 sec", list.options!![2].getTitle().toString())
    }

    /**
     * "Automatic" holds from the load, as "Never" does, when a switch is coming
     */
    @Test
    fun theAutomaticPauseHoldsTheVideoAsItLoads() {
        getPlayerData().setAfrPauseMs(PlayerData.AFR_PAUSE_AUTO)
        val controller = TestController(true)
        controller.modeSwitchComing = true

        controller.onVideoLoaded(null)

        assertEquals(listOf(false), playWhenReady)
    }

    /**
     * Another switch during the margin is held for till it's reported
     */
    @Test
    fun anotherSwitchDuringTheAutomaticMarginIsWaitedFor() {
        getPlayerData().setAfrPauseMs(PlayerData.AFR_PAUSE_AUTO)
        val controller = TestController(true)

        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)
        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(AutoFrameRateController.AUTO_PAUSE_MARGIN_MS, TimeUnit.MILLISECONDS)

        assertEquals(listOf(false), playWhenReady)

        controller.onModeEnd(true)
        ShadowLooper.idleMainLooper(AutoFrameRateController.AUTO_PAUSE_MARGIN_MS, TimeUnit.MILLISECONDS)

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * Without a switch, the video isn't stopped as it loads
     */
    @Test
    fun thePauseChosenByTheUserDoesntStopAVideoWithoutASwitch() {
        getPlayerData().setAfrPauseMs(1_500)
        val controller = TestController(true)

        controller.onVideoLoaded(null)

        assertEquals(emptyList<Boolean>(), playWhenReady)
    }

    /**
     * With the player hidden (e.g. background playback after Home) the display doesn't switch: the video isn't stopped for it
     */
    @Test
    fun aHiddenPlayerIsntHeldAtLoad() {
        val controller = TestController(true)
        controller.playerShown = false
        controller.modeSwitchComing = true
        controller.skipApply = true

        controller.onVideoLoaded(null)

        assertEquals(emptyList<Boolean>(), playWhenReady)
    }

    /**
     * Nor held or paused at the switch's start
     */
    @Test
    fun aHiddenPlayerIsntHeldAtTheSwitch() {
        getPlayerData().setAfrPauseMs(1_000)
        val controller = TestController(true)
        controller.playerShown = false

        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(6, TimeUnit.SECONDS)

        assertEquals(emptyList<Boolean>(), playWhenReady)
    }

    /**
     * The switch asked for while the player was hidden is asked for again as it's shown: its wait doesn't time out before the display
     * switches
     */
    @Test
    fun aPlayerShownAsksForTheSwitchAgain() {
        val controller = TestController(true)
        controller.onVideoLoaded(null)
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)
        controller.videoModeMissing = true
        controller.switchesCancelled = 0

        controller.onPlayerShown()

        assertEquals(1, controller.switchesCancelled)
    }

    /**
     * Paused for the pause chosen by the user all the same: another app may switch it (e.g. tvQuickActions)
     */
    @Test
    fun aDisplayOfOneModeIsPausedFor() {
        getPlayerData().setAfrPauseMs(1_000)
        val controller = TestController(true)

        controller.onModeError(null)
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * A switch the display didn't make, found as it timed out, doesn't pause the video playing all along for the pause chosen by the
     * user
     */
    @Test
    fun aSwitchNotMadeIsntPausedFor() {
        getPlayerData().setAfrPauseMs(1_000)
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
        playWhenReady.clear()

        controller.onModeError(MODE_50HZ)
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)

        assertEquals(emptyList<Boolean>(), playWhenReady)
    }

    @Test
    fun aCanceledSwitchEndsTheHold() {
        val controller = TestController(true)

        controller.onModeStart(MODE_50HZ, false)
        controller.onModeCancel("it matches")

        assertEquals(listOf(false, true), playWhenReady)
    }

    @Test
    fun aPausedVideoStaysPausedAfterTheSwitch() {
        val controller = TestController(false)

        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)

        assertEquals(listOf(false, false), playWhenReady)
    }

    @Test
    fun aPauseChosenByTheUserIsKept() {
        getPlayerData().setAfrPauseMs(1_000)
        val controller = TestController(true)

        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)

        assertEquals(listOf(false), playWhenReady)
    }

    /**
     * A switch Android says is seamless (e.g. HDMI QMS) is held as well: a display that doesn't make it so goes blank, and the video
     * played on unseen
     */
    @Test
    fun aSeamlessSwitchHoldsThePlayback() {
        val controller = TestController(true)

        controller.onModeStart(MODE_50HZ, true)
        controller.onModeEnd(true)

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * And paused for the pause chosen by the user
     */
    @Test
    fun aSeamlessSwitchPausesThePlayback() {
        getPlayerData().setAfrPauseMs(1_000)
        val controller = TestController(true)

        controller.onModeStart(MODE_50HZ, true)
        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * The end of the pause chosen by the user plays the video as it was
     */
    @Test
    fun thePauseChosenByTheUserEnds() {
        getPlayerData().setAfrPauseMs(1_000)
        val controller = TestController(true)

        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * The AFR applied again with no switch (e.g. the quality dialog closed) doesn't play a video paused by the user
     */
    @Test
    fun aCancelWithoutAPauseDoesntPlayTheVideo() {
        getPlayerData().setAfrPauseMs(1_000)
        val controller = TestController(true)

        controller.onModeCancel("it matches")

        assertEquals(emptyList<Boolean>(), playWhenReady)
    }

    /**
     * Next pressed during the pause chosen by the user: the next video isn't blocked by it (it stayed paused)
     */
    @Test
    fun aPauseOfThePreviousVideoDoesntBlockTheNext() {
        getPlayerData().setAfrPauseMs(1_500)
        val controller = TestController(true)
        controller.modeSwitchComing = true
        controller.onVideoLoaded(null)
        controller.onModeStart(MODE_50HZ, false)

        controller.onNewVideo(null)

        assertFalse(isPlayBlocked(controller))
    }

    /**
     * The same video loaded again with a block left over: it plays as its play state says
     */
    @Test
    fun aBlockLeftOverIsLetGoAndTheVideoPlays() {
        getPlayerData().setAfrPauseMs(1_500)
        val controller = TestController(true)
        controller.modeSwitchComing = true
        controller.onVideoLoaded(null)
        controller.modeSwitchComing = false
        playWhenReady.clear()

        controller.getStateController().restorePlayState() // the load's, while blocked
        controller.onVideoLoaded(null)

        assertEquals(listOf(true), playWhenReady)
        assertFalse(isPlayBlocked(controller))
    }

    /**
     * Held for a switch, the pause chosen meanwhile (the AFR applied again): the report doesn't play the video before the pause's end,
     * and that plays it as it was before the hold
     */
    @Test
    fun theHoldAndThePauseEachKeepTheirBlock() {
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)
        getPlayerData().setAfrPauseMs(1_000)
        controller.onModeStart(MODE_50HZ, false)

        controller.onModeEnd(true)

        assertEquals(listOf(false, false), playWhenReady)
        assertTrue(isPlayBlocked(controller))

        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)

        assertEquals(listOf(false, false, true), playWhenReady)
        assertFalse(isPlayBlocked(controller))
    }

    /**
     * Chosen by the user: the mode switched to is kept after the player (see ModeSyncManager#keepMode)
     */
    @Test
    fun theModeSwitchedToIsKeptWhenChosen() {
        keepModeSetUp(true)
        val controller = TestController(true)

        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)

        assertSame(MODE_50HZ, ModeSyncManager.instance().getKeptMode())
    }

    @Test
    fun theModeSwitchedToIsntKeptByDefault() {
        keepModeSetUp(false)
        val controller = TestController(true)

        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)

        assertFalse(ModeSyncManager.instance().isKeepingMode())
    }

    /**
     * Back in the original mode: the display's own again, nothing kept
     */
    @Test
    fun theOriginalModeIsntKept() {
        keepModeSetUp(true)
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)

        controller.onModeStart(Mode(7, 3840, 2160, 60f), false)
        controller.onModeEnd(true)

        assertFalse(ModeSyncManager.instance().isKeepingMode())
    }

    /**
     * The AFR not applied for a video (e.g. turned off): the mode kept is let go with the original restored
     */
    @Test
    fun theKeptModeIsLetGoWhenTheAfrIsntApplied() {
        keepModeSetUp(true)
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)
        getPlayerData().setAfrEnabled(false)

        controller.applyAfr()

        assertFalse(ModeSyncManager.instance().isKeepingMode())
    }

    /**
     * Not with the original mode taken as the one kept: the next video's player keeps the one before
     */
    @Test
    fun theOriginalModeStaysWhileAModeIsKept() {
        keepModeSetUp(true)
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)

        controller.onInit()

        assertSame(MODE_60HZ, AutoFrameRateHelperEntryPoint.from(RuntimeEnvironment.getApplication()).getOriginalMode())
    }

    /**
     * A switch that failed: the mode kept isn't the one a switch before was made to any more
     */
    @Test
    fun aFailedSwitchDoesntLeaveAStaleModeKept() {
        keepModeSetUp(true)
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)

        controller.onModeStart(Mode(8, 3840, 2160, 24f), false)
        controller.onModeError(null)

        assertTrue(ModeSyncManager.instance().getKeptMode() != MODE_50HZ)
    }

    /**
     * The previous video's switch reported late isn't this video's: it's neither kept nor said switched
     */
    @Test
    fun aSwitchOfThePreviousVideoIsForgottenForTheNext() {
        keepModeSetUp(true)
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)

        controller.onNewVideo(null)
        controller.onModeEnd(true)

        assertFalse(ModeSyncManager.instance().isKeepingMode())
    }

    /**
     * A card's preview with the AFR on: the mode kept after the player stays, and the preview isn't held for a switch back
     */
    @Test
    fun aCardPreviewLeavesTheKeptMode() {
        keepModeSetUp(true)
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)
        controller.isEmbed = true
        playWhenReady.clear()

        controller.applyAfr()

        assertSame(MODE_50HZ, ModeSyncManager.instance().getKeptMode())
        assertEquals(emptyList<Boolean>(), playWhenReady)
    }

    /**
     * No switch made (e.g. "Keep refresh rate" turned on during the video): the mode the display is in is kept
     */
    @Test
    fun theModeIsKeptWithNoSwitchMade() {
        keepModeSetUp(true)
        val controller = TestController(true)
        controller.appAfrActive = true
        controller.mode = MODE_50HZ

        controller.onModeCancel("it matches")

        assertSame(MODE_50HZ, ModeSyncManager.instance().getKeptMode())
    }

    /**
     * With the app's AFR not switching for the video (e.g. a Short), a cancel doesn't touch the mode kept
     */
    @Test
    fun aCancelWithTheAfrSkippedLeavesTheKeptMode() {
        keepModeSetUp(true)
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)

        controller.onModeCancel("in original mode")

        assertSame(MODE_50HZ, ModeSyncManager.instance().getKeptMode())
    }

    @Test
    fun theKeepOptionIsASubMenuOfMinimumRates() {
        val anyTitle = RuntimeEnvironment.getApplication().getString(R.string.auto_frame_rate_keep_mode_any)
        val list = AutoFrameRateController.createAutoFrameRateKeepModeCategory(
            RuntimeEnvironment.getApplication(),
            getPlayerData()
        )

        assertTrue(hasOption(list, anyTitle))
        assertTrue(hasOption(list, "50 Hz and above"))
        assertEquals(7, list.options!!.size) // Disabled, Any, 30, 40, 48, 50, 60
    }

    /**
     * With a lowest rate kept of 50 Hz: a 24 Hz mode lets the display go back to its own, a 50 Hz one is kept
     */
    @Test
    fun aModeBelowTheLowestRateKeptIsntKept() {
        keepModeSetUp(true)
        getPlayerData().setAfrKeepModeMinRate(50)
        val controller = TestController(true)

        controller.onModeStart(Mode(8, 3840, 2160, 24f), false)
        controller.onModeEnd(true)

        assertFalse(ModeSyncManager.instance().isKeepingMode())

        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)

        assertSame(MODE_50HZ, ModeSyncManager.instance().getKeptMode())
    }

    @Test
    fun theKeptRateAllowsForNtscRates() {
        assertTrue(ModeSyncManager.isKeptRate(24f, 0))
        assertTrue(ModeSyncManager.isKeptRate(50f, 50))
        assertTrue(ModeSyncManager.isKeptRate(49.95f, 50))
        assertTrue(ModeSyncManager.isKeptRate(59.94f, 60))
        assertTrue(ModeSyncManager.isKeptRate(47.952f, 48))
        assertTrue(ModeSyncManager.isKeptRate(60f, 50))
        assertFalse(ModeSyncManager.isKeptRate(23.976f, 30))
        assertFalse(ModeSyncManager.isKeptRate(50f, 60))
        assertFalse(ModeSyncManager.isKeptRate(47.952f, 50))
    }

    @Test
    fun aSkippedFrameRateMatchesItsNtscTwin() {
        val rates = listOf(48_000)

        assertTrue(AutoFrameRateController.isListedFrameRate(48f, rates))
        assertTrue(AutoFrameRateController.isListedFrameRate(47.952f, rates))
        assertFalse(AutoFrameRateController.isListedFrameRate(24f, rates))
        assertFalse(AutoFrameRateController.isListedFrameRate(50f, rates))
    }

    @Test
    fun aSkippedRefreshRateIsThatRateOnly() {
        val rates = listOf(47_952)

        assertTrue(AutoFrameRateController.isListedRefreshRate(48_000f / 1_001f, rates))
        assertFalse(AutoFrameRateController.isListedRefreshRate(48f, rates))
    }

    @Test
    fun theDisplaysRatesAreListedOnceLowestFirst() {
        val modes = arrayOf(MODE_60HZ, Mode(4, 1920, 1080, 60f), Mode(5, 3840, 2160, 48_000f / 1_001f), MODE_50HZ)

        assertEquals(listOf(47_952, 50_000, 60_000), AutoFrameRateController.getModeRates(modes))
    }

    /**
     * A video YouTube tells as 59 fps is played at 59.94 Hz: it got no mode, and the AFR wasn't engaged
     */
    @Test
    @Config(sdk = [31]) // the display's mode switching supported in Robolectric (see AutoFrameRateHintTest)
    fun aVideoToldAs59FpsIsSwitchedTo5994Hz() {
        keepModeSetUp(false)
        val helper = setDisplayRates(60f, 60_000f / 1_001f)
        videoFormat = ExoFormatItem.fromVideoSpec("1920,1080,59,avc1", false)

        assertEquals(60_000f / 1_001f, helper.getTargetMode(videoFormat)!!.refreshRate, 0.001f)
    }

    /**
     * A refresh rate skipped with another rate of the display left for the video: the AFR isn't skipped, the display switched to that
     * rate (see DisplaySyncHelper#setSkippedRefreshRates). It was skipped for the rate alone.
     */
    @Test
    @Config(sdk = [31])
    fun aSkippedRefreshRateGivesWayToAnotherRateOfTheDisplay() {
        keepModeSetUp(false)
        getPlayerData().setDoubleRefreshRateEnabled(false)
        getPlayerData().setAfrSkipRefreshRate(30_000, true)
        val helper = setDisplayRates(60f, 30f)
        helper.setDoubleRefreshRateEnabled(false)
        val controller = TestController(true)
        videoFormat = ExoFormatItem.fromVideoSpec("1920,1080,30,avc1", false)
        video = Video()

        controller.applyAfr()

        assertEquals(60f, helper.getTargetMode(videoFormat)!!.refreshRate, 0.01f)
    }

    /**
     * The double rate the same: 30 fps with 60 Hz skipped is played at 30 Hz, not skipped for 60 Hz
     */
    @Test
    @Config(sdk = [31])
    fun aSkippedDoubleRateGivesWayToTheSingleRate() {
        keepModeSetUp(false)
        getPlayerData().setDoubleRefreshRateEnabled(true)
        getPlayerData().setAfrSkipRefreshRate(60_000, true)
        val helper = setDisplayRates(60f, 30f)
        helper.setDoubleRefreshRateEnabled(true)
        val controller = TestController(true)
        videoFormat = ExoFormatItem.fromVideoSpec("1920,1080,30,avc1", false)
        video = Video()

        controller.applyAfr()

        assertEquals(30f, helper.getTargetMode(videoFormat)!!.refreshRate, 0.01f)
    }

    /**
     * The rate timed after the AFR was applied, of another mode: the display is switched to it, the video held for it as at a load
     */
    @Test
    fun aFrameRateTimedLateOfAnotherModeIsSwitchedTo() {
        val controller = lateFrameRateSetUp()
        controller.videoModeMissing = true

        controller.onFrameRateMeasured()
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)

        assertEquals(listOf(false), playWhenReady)
        assertEquals(2, controller.afrApplied)
    }

    @Test
    fun aFrameRateTimedLateOfTheModeChangesNothing() {
        val controller = lateFrameRateSetUp()

        controller.onFrameRateMeasured()
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)

        assertEquals(emptyList<Boolean>(), playWhenReady)
        assertEquals(1, controller.afrApplied)
    }

    /**
     * Android doesn't switch the display for a player hidden (e.g. background playback after Home): applied once it's shown again
     * (see AutoFrameRateController#onPlayerShown)
     */
    @Test
    fun aFrameRateTimedLateIsntSwitchedToWithThePlayerHidden() {
        val controller = lateFrameRateSetUp()
        controller.videoModeMissing = true
        controller.playerShown = false

        controller.onFrameRateMeasured()
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)

        assertEquals(1, controller.afrApplied)
    }

    /**
     * Timed after the switch made, in the margin of "Automatic": switched to its mode once the video is let go, not left in the mode of
     * the rate told for the whole video
     */
    @Test
    fun aFrameRateTimedLateDuringTheMarginIsSwitchedToOnceLetGo() {
        getPlayerData().setAfrPauseMs(PlayerData.AFR_PAUSE_AUTO)
        val controller = lateFrameRateSetUp()
        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)
        controller.videoModeMissing = true

        controller.onFrameRateMeasured()

        assertEquals(1, controller.afrApplied)

        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)

        assertEquals(2, controller.afrApplied)
    }

    /**
     * The same in the pause chosen by the user: once it ends
     */
    @Test
    fun aFrameRateTimedLateDuringThePauseIsSwitchedToOnceItEnds() {
        getPlayerData().setAfrPauseMs(1_000)
        val controller = lateFrameRateSetUp()
        controller.onModeStart(MODE_50HZ, false)
        controller.onModeEnd(true)
        controller.videoModeMissing = true

        controller.onFrameRateMeasured()

        assertEquals(1, controller.afrApplied)

        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)

        assertEquals(2, controller.afrApplied)
    }

    /**
     * On a display that doesn't report its switches (held for less), the hold at a load waits for the video's frame rate timed too: both
     * took 2 s, and the hold could end first, the video played a moment, then was held again for the switch
     */
    @Test
    @Config(sdk = [31])
    fun theHoldAtALoadWaitsForTheFrameRateTimedToo() {
        val unconfirmed = TestController(true)

        switchUnreported(unconfirmed)

        keepModeSetUp(false)
        setDisplayRates(60f, 60_000f / 1_001f)
        val controller = TestController(true)
        controller.appAfrActive = true
        controller.modeSwitchComing = true
        controller.skipApply = true // the AFR applied (counted only), no switch: the hold times out
        val format = ExoFormatItem.fromVideoSpec("1920,1080,60,avc1", false)!!
        format.setMeasuredFrameRate(0f)
        videoFormat = format
        video = Video()
        playWhenReady.clear()
        controller.onVideoLoaded(video)

        ShadowLooper.idleMainLooper(2_500, TimeUnit.MILLISECONDS)

        assertEquals(listOf(false), playWhenReady)

        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * Timed during the switch to the mode of the rate told: switched to its own instead (see AutoFrameRateHelper#apply)
     */
    @Test
    @Config(sdk = [31])
    fun aFrameRateTimedDuringASwitchToAnotherModeIsSwitchedToInstead() {
        val controller = switchInProgressSetUp()

        (videoFormat as ExoFormatItem).setMeasuredFrameRate(60f)
        controller.onFrameRateMeasured()

        assertEquals(2, controller.afrApplied)
    }

    @Test
    @Config(sdk = [31])
    fun aFrameRateTimedDuringASwitchToItsModeChangesNothing() {
        val controller = switchInProgressSetUp()

        (videoFormat as ExoFormatItem).setMeasuredFrameRate(59.94f)
        controller.onFrameRateMeasured()

        assertEquals(1, controller.afrApplied)
    }

    /**
     * A video told at the rate, being timed, loaded on a display of these refresh rates, in the first one
     */
    private fun frameRateTimedSetUp(frameRate: Float, vararg refreshRates: Float): TestController {
        keepModeSetUp(false)
        setDisplayRates(*refreshRates)
        val controller = TestController(true)
        controller.appAfrActive = true
        val format = ExoFormatItem.fromVideoSpec("1920,1080,${Math.round(frameRate)},avc1", false)!!
        format.setMeasuredFrameRate(0f)
        videoFormat = format
        video = Video()
        controller.onVideoLoaded(video)

        return controller
    }

    /**
     * A video loaded, the AFR applied (counted only), the rate not timed then
     */
    private fun lateFrameRateSetUp(): TestController {
        val controller = TestController(true)
        controller.appAfrActive = true
        controller.skipApply = true
        controller.onVideoLoaded(null)
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
        assertEquals(1, controller.afrApplied)
        playWhenReady.clear()

        return controller
    }

    /**
     * A video told as 60 fps, not timed, on a display of 60 and 59.94 Hz, switching to 59.94 Hz (the fps correction's)
     */
    private fun switchInProgressSetUp(): TestController {
        keepModeSetUp(false)
        val helper = setDisplayRates(60f, 60_000f / 1_001f)
        helper.setFpsCorrectionEnabled(true)
        val controller = TestController(true)
        controller.appAfrActive = true
        controller.skipApply = true
        videoFormat = ExoFormatItem.fromVideoSpec("1920,1080,60,avc1", false)
        video = Video()
        controller.onVideoLoaded(video)
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
        val ntscMode = helper.getTargetMode(videoFormat)!!
        assertEquals(60_000f / 1_001f, ntscMode.refreshRate, 0.001f)
        controller.onModeStart(ntscMode, false)
        assertEquals(1, controller.afrApplied)

        return controller
    }

    /**
     * A refresh rate chosen to skip lets go of a mode kept at it: the app's screens stayed in it till a video played
     */
    @Test
    fun aKeptModeAtARefreshRateChosenToSkipIsLetGo() {
        keepModeSetUp(true)
        val category = AutoFrameRateController.createAutoFrameRateSkipRefreshRatesCategory(
            RuntimeEnvironment.getApplication(),
            getPlayerData()
        )
        val rateMilli = Math.round(UhdHelper(RuntimeEnvironment.getApplication()).supportedModes[0].refreshRate * 1000)
        ModeSyncManager.instance().keepMode(Mode(9, 3840, 2160, rateMilli / 1000f))

        category.options!![0].onSelect(true)

        assertFalse(ModeSyncManager.instance().isKeepingMode())
        getPlayerData().setAfrSkipRefreshRate(rateMilli, false)
    }

    /**
     * With the AFR off nothing is kept: "Disabled" is the option chosen, whatever the keep mode left on
     */
    @Test
    fun theKeepOptionIsDisabledWithTheAfrOff() {
        keepModeSetUp(true)
        getPlayerData().setAfrEnabled(false)

        val list = AutoFrameRateController.createAutoFrameRateKeepModeCategory(
            RuntimeEnvironment.getApplication(),
            getPlayerData()
        )

        assertTrue(list.options!![0].isSelected())
        assertFalse(list.options!![1].isSelected())
    }

    /**
     * Switches the display didn't report: each hold times out, then the switch's own timeout (15 s) finds it made (see
     * DisplaySyncHelper#onModeChanged)
     */
    private fun switchUnreported(controller: TestController) {
        for (i in 0 until AutoFrameRateController.UNCONFIRMED_SWITCHES) {
            controller.onModeStart(MODE_50HZ, false)
            ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)
            controller.onModeEnd(false)
        }
    }

    /**
     * Audit 1: the system switched the display for the surface's frame rate (seamless, e.g. HDMI QMS) as the video loaded: the AFR is
     * applied then, not half a second on, and the switch is told as made, not as "No switch: ... matches"
     */
    @Test
    fun aSwitchTheSystemMakesIsAppliedForAtOnce() {
        val controller = TestController(true)
        controller.modeSwitchComing = true
        controller.skipApply = true
        controller.hintTarget = MODE_50HZ
        controller.hintSent = true
        controller.mode = MODE_60HZ
        controller.onVideoLoaded(null)
        playWhenReady.clear()

        controller.mode = MODE_50HZ // the system's switch
        ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS)

        assertEquals(1, controller.afrApplied)

        controller.onModeCancel("3840x2160@50 matches") // the display in the video's mode already (see DisplaySyncHelper#syncDisplayMode)

        assertEquals(listOf(true), playWhenReady)

        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)

        assertEquals(1, controller.afrApplied) // not again at the delay
    }

    /**
     * No switch of the system's: applied at the delay, as before
     */
    @Test
    fun withoutASwitchOfTheSystemsTheAfrWaitsForTheDelay() {
        val controller = TestController(true)
        controller.modeSwitchComing = true
        controller.skipApply = true
        controller.hintTarget = MODE_50HZ
        controller.hintSent = true
        controller.mode = MODE_60HZ
        controller.onVideoLoaded(null)

        ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS)

        assertEquals(0, controller.afrApplied)

        ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS)

        assertEquals(1, controller.afrApplied)
    }

    /**
     * Audit 2: loaded again during the hold, without the engine released (e.g. the same video): the play state the hold saved, not the
     * player's pause event for it, is restored. The video stayed paused.
     */
    @Test
    fun aVideoLoadedAgainDuringTheHoldPlays() {
        val controller = TestController(true)
        controller.modeSwitchComing = true
        controller.skipApply = true
        controller.onVideoLoaded(null)
        controller.getStateController().setPlayEnabled(false) // the player's pause event, from the hold
        controller.getStateController().restorePlayState() // the load again: waits for the hold
        playWhenReady.clear()
        controller.modeSwitchComing = false

        controller.onVideoLoaded(null)

        assertEquals(listOf(true), playWhenReady)
    }

    /**
     * Audit 2: loaded again during the hold, for a switch again: held on, not played a moment between the two holds
     */
    @Test
    fun aVideoLoadedAgainForASwitchIsntPlayedBetweenTheHolds() {
        val controller = TestController(true)
        controller.modeSwitchComing = true
        controller.skipApply = true
        controller.onVideoLoaded(null)
        controller.getStateController().restorePlayState() // the load again: waits for the hold
        playWhenReady.clear()

        controller.onVideoLoaded(null)

        assertEquals(listOf(false), playWhenReady)
    }

    /**
     * Audit 2: paused by the user during the hold: stays paused once it's let go. The hold played over the pause.
     */
    @Test
    fun aPausePressedDuringTheHoldIsKept() {
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)

        controller.onPauseClicked()
        controller.onModeEnd(true)

        assertEquals(listOf(false, false), playWhenReady)
    }

    @Test
    fun aPausePressedDuringThePauseIsKept() {
        getPlayerData().setAfrPauseMs(3_000)
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)

        controller.onPauseClicked()
        ShadowLooper.idleMainLooper(3, TimeUnit.SECONDS)

        assertEquals(listOf(false, false), playWhenReady)
    }

    @Test
    fun aPlayPressedDuringTheHoldIsKept() {
        val controller = TestController(false)
        controller.onModeStart(MODE_50HZ, false)

        controller.onPlayClicked()
        controller.onModeEnd(true)

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * Audit 2: the player closed during the hold: its block of the play state isn't left for the next player's load
     */
    @Test
    fun thePlayerClosedDuringTheHoldLeavesNoBlock() {
        val controller = TestController(true)
        controller.modeSwitchComing = true
        controller.skipApply = true
        controller.onVideoLoaded(null)

        controller.onFinish()
        controller.getStateController().restorePlayState() // the next load

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * Audit 3: a card's preview stopped isn't the player's: no stop for the AFR daemon (see TvQuickActions#sendStopAFR)
     */
    @Test
    fun aCardPreviewStoppedDoesntStopTheAfrDaemon() {
        getPlayerData().setAfrEnabled(true)
        val controller = TestController(true)
        controller.isEmbed = true

        controller.onEngineReleased()
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)

        assertFalse(isAfrStopSent())
    }

    /**
     * Audit 3: the stop for the engine released isn't sent once a video is loaded: it undid the start for the video
     */
    @Test
    fun theAfrDaemonIsntStoppedForAVideoLoadedSoon() {
        getPlayerData().setAfrEnabled(true)
        val controller = TestController(true)
        controller.skipApply = true

        controller.onEngineReleased()
        controller.onVideoLoaded(null)
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)

        assertFalse(isAfrStopSent())
    }

    /**
     * The player's engine released, no video after: the stop is sent, as before
     */
    @Test
    fun thePlayerLeftStopsTheAfrDaemon() {
        getPlayerData().setAfrEnabled(true)
        val controller = TestController(true)

        controller.onEngineReleased()
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)

        assertTrue(isAfrStopSent())
    }

    /**
     * Audit 5: into PIP during the hold: let go, the switch called off. The PIP video stayed still till the timeout (5 s).
     */
    @Test
    fun theHoldIsLetGoInPip() {
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)
        controller.switchesCancelled = 0

        controller.onPlayerHidden()

        assertEquals(listOf(false, true), playWhenReady)
        assertEquals(1, controller.switchesCancelled)
    }

    @Test
    fun thePauseIsLetGoInPip() {
        getPlayerData().setAfrPauseMs(3_000)
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)

        controller.onPlayerHidden()

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * Audit 6: the video's track changed to one the display's mode doesn't show evenly (e.g. Audio only turned off, another quality):
     * held for and switched again
     */
    @Test
    fun aTrackOfAnotherModeIsSwitchedFor() {
        val controller = trackSetUp()

        controller.onTrackChanged(ExoFormatItem.fromVideoSpec("3840,2160,25,vp9", false))

        assertEquals(listOf(false), playWhenReady)

        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)

        assertEquals(1, controller.afrApplied)
    }

    /**
     * One the display's mode shows evenly (e.g. 30 fps on 60 Hz): no switch for it
     */
    @Test
    fun aTrackPlayedEvenlyIsntSwitchedFor() {
        val controller = trackSetUp()
        controller.playedEvenly = true

        controller.onTrackChanged(ExoFormatItem.fromVideoSpec("3840,2160,30,vp9", false))
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)

        assertEquals(emptyList<Boolean>(), playWhenReady)
        assertEquals(0, controller.afrApplied)
    }

    @Test
    fun aTrackOfTheModeIsntSwitchedFor() {
        val controller = trackSetUp()
        controller.targetMode = MODE_60HZ

        controller.onTrackChanged(ExoFormatItem.fromVideoSpec("3840,2160,60,vp9", false))
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)

        assertEquals(0, controller.afrApplied)
    }

    /**
     * Changed during the hold: looked at once it's let go
     */
    @Test
    fun aTrackChangedDuringTheHoldIsSwitchedForOnceLetGo() {
        val controller = trackSetUp()
        val track = ExoFormatItem.fromVideoSpec("3840,2160,25,vp9", false)
        videoFormat = track
        controller.onModeStart(MODE_60HZ, false)

        controller.onTrackChanged(track)
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)

        assertEquals(0, controller.afrApplied)

        controller.onModeEnd(true)
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)

        assertEquals(1, controller.afrApplied)
    }

    /**
     * Changed during a switch nothing was held for (e.g. Audio only turned on, then off before the display reported it): looked at
     * once the switch ends. It was dropped, and the video played in the mode of the switch till the next one.
     */
    @Test
    fun aTrackChangedDuringASwitchNotHeldForIsSwitchedForOnceItEnds() {
        val controller = trackSetUp()
        val track = ExoFormatItem.fromVideoSpec("3840,2160,25,vp9", false)
        videoFormat = track
        getPlayerData().setVideoOff(true)
        controller.onModeStart(MODE_60HZ, false) // Audio only: not held
        getPlayerData().setVideoOff(false)

        controller.onTrackChanged(track)
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)

        assertEquals(0, controller.afrApplied)

        controller.onModeEnd(true)
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)

        assertEquals(1, controller.afrApplied)
    }

    /**
     * The video loaded, the AFR applied, the display in 60 Hz, a 50 Hz mode for the next track
     */
    private fun trackSetUp(): TestController {
        getPlayerData().setAfrEnabled(true)
        val controller = TestController(true)
        controller.skipApply = true
        controller.onVideoLoaded(null)
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)
        controller.afrApplied = 0
        playWhenReady.clear()
        controller.appAfrActive = true
        controller.mode = MODE_60HZ
        controller.targetMode = MODE_50HZ

        return controller
    }

    /**
     * Audit 6: Audio only: nothing to see, the sound isn't stopped for the display's switch
     */
    @Test
    fun audioOnlyIsntHeldForASwitch() {
        getPlayerData().setVideoOff(true)
        val controller = TestController(true)

        controller.onModeStart(MODE_50HZ, false)

        assertEquals(emptyList<Boolean>(), playWhenReady)
    }

    /**
     * Audit 6: the video's format gone by the time the AFR is applied: told as no switch, the hold let go. It waited out its 5 s.
     */
    @Test
    fun aFormatUnknownAtTheApplyLetsTheHoldGo() {
        getPlayerData().setAfrEnabled(true)
        val controller = TestController(true)
        controller.testActivity = Robolectric.buildActivity(Activity::class.java).setup().get()
        controller.modeSwitchComing = true
        video = Video()
        controller.onVideoLoaded(video)

        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * Audit 8: a hold timed out while the switch goes on (5 s against its 15 s) is counted as not reported once the switch ends so
     */
    @Test
    fun aHoldTimedOutIsCountedOnceTheSwitchEndsUnreported() {
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)

        assertEquals(0, controller.getUnconfirmedSwitches())

        controller.onModeEnd(false)

        assertEquals(1, controller.getUnconfirmedSwitches())
    }

    /**
     * Audit 8: a switch the display refused isn't one it didn't report: two of a broken mode cut the holds of the modes that switch
     */
    @Test
    fun aSwitchRefusedAfterTheHoldIsntCounted() {
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)

        controller.onModeError(MODE_50HZ) // as DisplaySyncHelper#onModeChanged tells it
        controller.onModeEnd(false)

        assertEquals(0, controller.getUnconfirmedSwitches())
    }

    /**
     * Ended unreported while still held (e.g. for the video loaded again): counted once
     */
    @Test
    fun aSwitchEndedUnreportedDuringAHoldIsCountedOnce() {
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)
        controller.modeSwitchComing = true
        controller.skipApply = true
        controller.onVideoLoaded(null) // held again, the switch going on

        controller.onModeEnd(false)

        assertEquals(1, controller.getUnconfirmedSwitches())
    }

    /**
     * Audit 8: another display (e.g. another TV or AVR) reports its switches or not on its own: the count starts again
     */
    @Test
    fun theSwitchesNotReportedAreForgottenOnAnotherDisplay() {
        val controller = TestController(true)
        controller.modesSignatureValue = "3840x2160@60"
        switchUnreported(controller)

        assertEquals(AutoFrameRateController.UNCONFIRMED_SWITCHES, controller.getUnconfirmedSwitches())

        controller.modesSignatureValue = "1920x1080@60"

        assertEquals(0, controller.getUnconfirmedSwitches())
    }

    /**
     * Audit 9: Amazon's overlay shown before the switch (see UhdHelper#getSwitchStartDelayMs) isn't taken from the hold
     */
    @Test
    fun theHoldWaitsForAmazonsOverlayToo() {
        val controller = TestController(true)
        controller.switchStartDelay = 2_000
        controller.onModeStart(MODE_50HZ, false)

        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)

        assertEquals(listOf(false), playWhenReady)

        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)

        assertEquals(listOf(false, true), playWhenReady)
    }

    @Test
    fun thePauseWaitsForAmazonsOverlayToo() {
        getPlayerData().setAfrPauseMs(3_000)
        val controller = TestController(true)
        controller.switchStartDelay = 2_000
        controller.onModeStart(MODE_50HZ, false)

        ShadowLooper.idleMainLooper(3, TimeUnit.SECONDS)

        assertEquals(listOf(false), playWhenReady)

        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)

        assertEquals(listOf(false, true), playWhenReady)
    }

    /**
     * Audit 11: a setting changed in the AFR panel of the player's button applies with the AFR as it closes
     */
    @Test
    fun aSettingChangedInThePanelIsAppliedWithTheAfr() {
        val controller = TestController(true)
        val helper = AutoFrameRateHelperEntryPoint.from(RuntimeEnvironment.getApplication())
        helper.setFpsCorrectionEnabled(savedFpsCorrection)
        getPlayerData().setAfrFpsCorrectionEnabled(!savedFpsCorrection)

        controller.applyAfr()

        assertEquals(!savedFpsCorrection, helper.isFpsCorrectionEnabled())
    }

    /**
     * Audit 11: the AFR turned off while the player was away: applied as it's back, the display restored
     */
    @Test
    fun theAfrTurnedOffWhileAwayIsAppliedOnResume() {
        getPlayerData().setAfrEnabled(true)
        val controller = TestController(true)
        controller.onVideoLoaded(null)
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)
        getPlayerData().setAfrEnabled(false)
        controller.afrApplied = 0

        controller.onViewResumed()

        assertEquals(1, controller.afrApplied)
    }

    @Test
    fun withTheAfrOffAllAlongNothingIsAppliedOnResume() {
        getPlayerData().setAfrEnabled(false)
        val controller = TestController(true)
        controller.onVideoLoaded(null)
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)
        controller.afrApplied = 0

        controller.onViewResumed()

        assertEquals(0, controller.afrApplied)
    }

    /**
     * Audit 17: with the AFR off the display isn't read at the player's start, nor the boot resolution written
     */
    @Test
    fun theDisplayIsntReadAtTheStartWithTheAfrOff() {
        setDisplayRates(60f, 50f)
        getPlayerData().setAfrEnabled(false)
        val controller = TestController(true)
        controller.testActivity = Robolectric.buildActivity(Activity::class.java).setup().get()

        controller.onInit()

        assertNull(AutoFrameRateHelperEntryPoint.from(RuntimeEnvironment.getApplication()).getOriginalMode())
    }

    @Test
    fun theDisplayIsReadAtTheStartWithTheAfrOn() {
        setDisplayRates(60f, 50f)
        getPlayerData().setAfrEnabled(true)
        val controller = TestController(true)
        controller.testActivity = Robolectric.buildActivity(Activity::class.java).setup().get()

        controller.onInit()

        assertNotNull(AutoFrameRateHelperEntryPoint.from(RuntimeEnvironment.getApplication()).getOriginalMode())
    }

    /**
     * Audit 17: turned on after the player started: the display's mode before the first switch is saved as the original
     */
    @Test
    fun theOriginalModeIsSavedWithTheAfrTurnedOnLater() {
        setDisplayRates(60f, 50f)
        getPlayerData().setAfrEnabled(true)
        val controller = TestController(true)
        controller.testActivity = Robolectric.buildActivity(Activity::class.java).setup().get()
        video = Video()

        controller.applyAfr()

        assertNotNull(AutoFrameRateHelperEntryPoint.from(RuntimeEnvironment.getApplication()).getOriginalMode())
    }

    /**
     * Audit 2: loaded again during the hold, for a pause of the user's this time (the setting changed): the pause's block is taken
     * before the hold's is let go, not played a moment between
     */
    @Test
    fun aVideoLoadedAgainFromTheHoldToThePauseIsntPlayedBetween() {
        val controller = TestController(true)
        controller.modeSwitchComing = true
        controller.skipApply = true
        controller.onVideoLoaded(null)
        controller.getStateController().restorePlayState() // the load again: waits for the hold
        getPlayerData().setAfrPauseMs(3_000)
        playWhenReady.clear()

        controller.onVideoLoaded(null)

        assertFalse(playWhenReady.contains(true))
    }

    /**
     * Audit 8: another switch asked for (here with the player hidden): the hold timed out before is forgotten, not counted at its end
     */
    @Test
    fun aSwitchAskedForAgainForgetsTheHoldTimedOutBefore() {
        val controller = TestController(true)
        controller.onModeStart(MODE_50HZ, false)
        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)
        controller.playerShown = false

        controller.onModeStart(MODE_60HZ, false)
        controller.onModeEnd(false)

        assertEquals(0, controller.getUnconfirmedSwitches())
    }

    /**
     * Audit fix: onInit() gives AutoFrameRateHelper the app context even when AFR starts off (without reading the display),
     * so isSupportedAsRead() / HQ dialog AFR options and enabling AFR later work on the first video.
     */
    @Test
    fun afrIsSupportedAfterOnInitWithAfrOff() {
        AutoFrameRateHelper.resetForTesting()
        setDisplayRates(60f, 50f)
        getPlayerData().setAfrEnabled(false)
        val controller = TestController(true)
        controller.testActivity = Robolectric.buildActivity(Activity::class.java).setup().get()

        controller.onInit()

        assertNull(AutoFrameRateHelperEntryPoint.from(RuntimeEnvironment.getApplication()).getOriginalMode())
        assertTrue(AutoFrameRateHelperEntryPoint.from(RuntimeEnvironment.getApplication()).isSupportedAsRead())
    }

    /**
     * Audit fix: dropping playback blocks on player close does not restore a pending play state from the previous load.
     */
    @Test
    fun droppingPlaybackBlocksOnFinishDoesNotRestorePendingPlayState() {
        val controller = TestController(true)
        controller.modeSwitchComing = true
        controller.skipApply = true
        controller.onVideoLoaded(null)
        controller.getStateController().restorePlayState()
        playWhenReady.clear()

        controller.onFinish()

        assertTrue(playWhenReady.isEmpty())
    }

    /**
     * Audit fix: dropping playback blocks on video switch does not restore the previous video's pending play state.
     */
    @Test
    fun droppingPlaybackBlocksOnNewVideoDoesNotRestorePendingPlayState() {
        val controller = TestController(true)
        controller.modeSwitchComing = true
        controller.skipApply = true
        controller.onVideoLoaded(null)
        controller.getStateController().restorePlayState()
        playWhenReady.clear()

        controller.onNewVideo(Video())

        assertTrue(playWhenReady.isEmpty())
    }

    private fun keepModeSetUp(keepMode: Boolean) {
        getPlayerData().setAfrEnabled(true)
        getPlayerData().setAfrKeepModeEnabled(keepMode)
        setOriginalMode(MODE_60HZ)
    }

    private companion object {
        private val MODE_50HZ = Mode(2, 3840, 2160, 50f)
        private val MODE_60HZ = Mode(1, 3840, 2160, 60f)

        private fun isPlayBlocked(controller: AutoFrameRateController): Boolean {
            val stateField = AutoFrameRateController::class.java.getDeclaredField("mStateController")
            stateField.isAccessible = true
            val blockField = VideoStateController::class.java.getDeclaredField("mPlayBlocks")
            blockField.isAccessible = true
            return (blockField.get(stateField.get(controller)) as Set<*>).isNotEmpty()
        }

        private fun getPlayerData(): PlayerData = PlayerDataEntryPoint.from(RuntimeEnvironment.getApplication())

        /**
         * The display the app's AFR switches, with modes of these refresh rates at its size, in the first one
         */
        private fun setDisplayRates(vararg refreshRates: Float): AutoFrameRateHelper {
            val helper = AutoFrameRateHelperEntryPoint.from(RuntimeEnvironment.getApplication())
            val current = helper.getCurrentMode()!!
            val modes = Array(refreshRates.size) { i ->
                displayMode(current.modeId + i, current.physicalWidth, current.physicalHeight, refreshRates[i])
            }

            org.robolectric.shadows.ShadowDisplayManager.setSupportedModes(android.view.Display.DEFAULT_DISPLAY, *modes)
            // The display's mode found: not passing for nothing
            assertEquals(refreshRates[0], helper.getCurrentMode()!!.refreshRate, 0.01f)

            return helper
        }

        private fun displayMode(id: Int, width: Int, height: Int, refreshRate: Float): android.view.Display.Mode {
            val constructor = android.view.Display.Mode::class.java.getDeclaredConstructor(Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Float::class.javaPrimitiveType)
            constructor.isAccessible = true
            return constructor.newInstance(id, width, height, refreshRate)
        }

        private fun setOriginalMode(mode: Mode?) {
            val helperField = AutoFrameRateHelper::class.java.getDeclaredField("syncHelper")
            helperField.isAccessible = true
            val syncHelper = helperField.get(AutoFrameRateHelperEntryPoint.from(RuntimeEnvironment.getApplication()))
            val modeField = DisplaySyncHelper::class.java.getDeclaredField("originalMode")
            modeField.isAccessible = true
            modeField.set(syncHelper, mode)
        }

        private fun hasOption(category: OptionCategory, title: String): Boolean {
            for (item in category.options!!) {
                if (title == item.getTitle().toString()) {
                    return true
                }
            }

            return false
        }

        private fun isAfrStopSent(): Boolean {
            for (intent in shadowOf(RuntimeEnvironment.getApplication()).getBroadcastIntents()) {
                val action = intent.action
                if (action != null && action.endsWith(".STOP_AFR")) {
                    return true
                }
            }

            return false
        }
    }

    private inner class TestController(playEnabled: Boolean) : AutoFrameRateController() {
        private val player: PlaybackView = recordingPlayer()
        var modeSwitchComing = false
        var videoModeMissing = false
        var appAfrActive = false
        var isEmbed = false
        var mode: Mode? = null
        var afrApplied = 0
        var skipApply = false
        var playerShown = true
        var switchesCancelled = 0

        /**
         * Overrides the mode worked out at a load (see updateHintAndBackend) when set
         */
        var hintTarget: Mode? = null
        var hintSent: Boolean? = null
        var targetMode: Mode? = null
        var playedEvenly = false
        var switchStartDelay = 0L
        var modesSignatureValue: String? = null
        var testActivity: Activity? = null

        init {
            setAltContext(RuntimeEnvironment.getApplication())

            // The player's, for the play state and the controls it restores (see VideoStateController#restorePlayState)
            val stateController = object : VideoStateController() {
                override fun getPlayer(): PlaybackView = player
            }
            stateController.setPlayEnabled(playEnabled)
            val field = AutoFrameRateController::class.java.getDeclaredField("mStateController")
            field.isAccessible = true
            field.set(this, stateController)
        }

        override fun getPlayer(): PlaybackView = player

        override fun isModeSwitchComing(targetMode: Mode?): Boolean = modeSwitchComing

        override fun isVideoModeMissing(): Boolean = videoModeMissing

        override fun isAppAfrActive(): Boolean = appAfrActive

        override fun isEmbedPlayer(): Boolean = isEmbed

        override fun isPlayerShown(): Boolean = playerShown

        override fun cancelPendingSwitch() {
            switchesCancelled++
            super.cancelPendingSwitch()
        }

        override fun getCurrentMode(): Mode? = mode

        override fun updateHintAndBackend(): Mode? {
            val mode = super.updateHintAndBackend()

            return hintTarget ?: mode
        }

        override fun isFrameRateHintSent(): Boolean = hintSent ?: super.isFrameRateHintSent()

        override fun getTargetMode(format: FormatItem?): Mode? = targetMode

        override fun isPlayedEvenly(format: FormatItem?): Boolean = playedEvenly

        override fun getSwitchStartDelayMs(): Long = switchStartDelay

        override fun getModesSignature(): String? = modesSignatureValue

        override fun getActivity(): Activity? = testActivity ?: super.getActivity()

        override fun applyAfr() {
            afrApplied++

            if (!skipApply) {
                super.applyAfr()
            }
        }

        fun getStateController(): VideoStateController {
            val field = AutoFrameRateController::class.java.getDeclaredField("mStateController")
            field.isAccessible = true
            return field.get(this) as VideoStateController
        }
    }

    /**
     * Records setPlayWhenReady, returns the defaults (false, 0, null) for every call
     */
    private fun recordingPlayer(): PlaybackView {
        val handler = java.lang.reflect.InvocationHandler { _, method, args ->
            when (method.name) {
                "setPlayWhenReady" -> playWhenReady.add(args!![0] as Boolean)

                "showOverlay" -> showOverlay.add(args!![0] as Boolean)

                "getVideoFormat" -> videoFormat

                "getVideo" -> video

                "getDurationMs" -> if (video != null) 600_000L else 0L

                else -> when (method.returnType) {
                    Boolean::class.javaPrimitiveType -> false
                    Int::class.javaPrimitiveType -> 0
                    Long::class.javaPrimitiveType -> 0L
                    Float::class.javaPrimitiveType -> 0f
                    Double::class.javaPrimitiveType -> 0.0
                    else -> null
                }
            }
        }
        return Proxy.newProxyInstance(
            PlaybackView::class.java.classLoader,
            arrayOf<Class<*>>(PlaybackView::class.java),
            handler
        ) as PlaybackView
    }
}
