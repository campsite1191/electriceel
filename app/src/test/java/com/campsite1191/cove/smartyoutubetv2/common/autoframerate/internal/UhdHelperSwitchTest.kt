package com.campsite1191.cove.playback.autoframerate.internal

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.Display
import android.view.Window
import com.campsite1191.cove.playback.autoframerate.internal.DisplayHolder.Mode
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.time.Duration
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowApplication
import org.robolectric.shadows.ShadowBuild
import org.robolectric.shadows.ShadowDisplay
import org.robolectric.shadows.ShadowDisplayManager

/**
 * The switch the window asks for (see UhdHelper#setPreferredDisplayModeId): given to the window, Amazon's overlay, and the display
 * it waits for
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UhdHelperSwitchTest {
    private lateinit var activity: Activity
    private lateinit var window: Window
    private lateinit var helper: UhdHelper
    private val callbacks = ArrayList<Mode?>()
    private var attributesChanged = 0

    @Before
    fun setUp() {
        val display: ShadowDisplay = Shadow.extract(ShadowDisplay.getDefaultDisplay())
        display.setRealWidth(3840)
        display.setRealHeight(2160)
        // The display's mode in Robolectric is id 0: listed too, for the display to find it
        listModes()
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        window = activity.window
        val callback = window.callback
        // Counts the window given its attributes (see Window#setAttributes)
        val handler = InvocationHandler { _, method, args ->
            if (method.name == "onWindowAttributesChanged") {
                attributesChanged++
            }
            method.invoke(callback, *args.orEmpty())
        }
        window.callback = Proxy.newProxyInstance(
            Window.Callback::class.java.classLoader,
            arrayOf(Window.Callback::class.java),
            handler
        ) as Window.Callback
        helper = UhdHelper(activity)
        helper.registerModeChangeListener(object : UhdHelperListener {
            override fun onModeChanged(mode: Mode?) {
                callbacks.add(mode)
            }
        })
    }

    @After
    fun tearDown() {
        helper.cancelPendingSwitch()
        UhdHelper.resetDefaultModeSize()
    }

    @Test
    fun aModeTheWindowAskedForAlreadyIsGivenToItAgain() {
        // E.g. a switch before that timed out: the window asks for the mode and its rate, the display stayed where it was
        UhdHelper.pinPreferredDisplayModeId(window, UHD_24)
        assertEquals(UHD_24, window.attributes.preferredDisplayModeId)
        assertEquals(24f, window.attributes.preferredRefreshRate, 0f)
        attributesChanged = 0

        helper.setPreferredDisplayModeId(window, UHD_24, false)

        assertEquals("given to the window", 1, attributesChanged)
        assertEquals(UHD_24, window.attributes.preferredDisplayModeId)
        assertEquals(24f, window.attributes.preferredRefreshRate, 0f)
        assertTrue(helper.isSwitchPending(window, UHD_24))
    }

    @Test
    fun aModeAskedForIsGivenToTheWindowWithItsRate() {
        helper.setPreferredDisplayModeId(window, UHD_24, false)

        assertEquals(1, attributesChanged)
        assertEquals(UHD_24, window.attributes.preferredDisplayModeId)
        assertEquals(24f, window.attributes.preferredRefreshRate, 0f)
    }

    @Test
    fun theOverlaysStateIsHeardFromAmazonsApp() {
        helper.setPreferredDisplayModeId(window, UHD_24, false)

        val receiver = findReceiver(UhdHelper.MODESWITCH_OVERLAY_STATE_CHANGED)

        assertNotNull("registered", receiver)
        assertTrue("exported: the broadcast is another app's", (receiver!!.flags and Context.RECEIVER_EXPORTED) != 0)
        assertEquals(0, receiver.flags and Context.RECEIVER_NOT_EXPORTED)
    }

    @Test
    fun onFireTvAUhdSwitchWaitsForTheOverlay() {
        fireTv()

        helper.setPreferredDisplayModeId(window, UHD_24, true)

        assertTrue("the overlay asked for", isSent(UhdHelper.MODESWITCH_OVERLAY_ENABLE))
        assertEquals(UhdHelper.SHOW_INTERSTITIAL_TIMEOUT_DELAY_MS.toLong(), helper.getSwitchStartDelayMs())
        assertEquals("not asked for yet", 0, window.attributes.preferredDisplayModeId)
        assertTrue(helper.isSwitchPending(window, UHD_24))

        idle(UhdHelper.SHOW_INTERSTITIAL_TIMEOUT_DELAY_MS)

        assertEquals("the overlay's broadcast not come: asked for at its timeout", UHD_24, window.attributes.preferredDisplayModeId)
        assertEquals(0L, helper.getSwitchStartDelayMs())
    }

    @Test
    fun onFireTvAnFhdSwitchDoesntWait() {
        fireTv()

        helper.setPreferredDisplayModeId(window, FHD_24, true)

        assertFalse(isSent(UhdHelper.MODESWITCH_OVERLAY_ENABLE))
        assertEquals(0L, helper.getSwitchStartDelayMs())
        assertEquals(FHD_24, window.attributes.preferredDisplayModeId)
    }

    @Test
    fun elsewhereThereIsNoOverlay() {
        helper.setPreferredDisplayModeId(window, UHD_24, true)

        assertFalse(isSent(UhdHelper.MODESWITCH_OVERLAY_ENABLE))
        assertEquals(0L, helper.getSwitchStartDelayMs())
        assertEquals(UHD_24, window.attributes.preferredDisplayModeId)
    }

    @Test
    fun theOverlayIsTakenDownForASwitchCalledOffBeforeItsState() {
        fireTv()
        helper.setPreferredDisplayModeId(window, UHD_24, true)
        clearBroadcasts()

        helper.cancelPendingSwitch()

        assertTrue("taken down", isSent(UhdHelper.MODESWITCH_OVERLAY_DISABLE))
        assertEquals(0L, helper.getSwitchStartDelayMs())
        assertFalse(helper.isSwitchPending(window, UHD_24))
    }

    @Test
    fun theOverlayIsTakenDownOnceForASwitchTimedOut() {
        fireTv()
        helper.setPreferredDisplayModeId(window, UHD_24, true)
        idle(UhdHelper.SHOW_INTERSTITIAL_TIMEOUT_DELAY_MS)
        clearBroadcasts()

        idle(UhdHelper.SET_MODE_TIMEOUT_DELAY_MS)

        assertEquals(1, countSent(UhdHelper.MODESWITCH_OVERLAY_DISABLE))
        assertEquals("told as timed out", 1, callbacks.size)
        assertNull(callbacks[0])

        // The next switch with no overlay (FHD) called off
        helper.setPreferredDisplayModeId(window, FHD_24, true)
        clearBroadcasts()
        helper.cancelPendingSwitch()

        assertEquals("not again", 0, countSent(UhdHelper.MODESWITCH_OVERLAY_DISABLE))
    }

    @Test
    fun noOverlayIsTakenDownWhenNoneWasAskedFor() {
        helper.setPreferredDisplayModeId(window, UHD_24, false)
        clearBroadcasts()

        helper.cancelPendingSwitch()

        assertFalse(isSent(UhdHelper.MODESWITCH_OVERLAY_DISABLE))
    }

    @Test
    fun anotherDisplaysChangeIsntTakenForTheSwitchs() {
        // The display's mode is the size and rate asked for under another id: its change would be the switch done (see MODE_CHANGED_MSG)
        val other = ShadowDisplayManager.addDisplay("w480dp-h270dp")
        helper.setPreferredDisplayModeId(window, UHD_60, false)
        idle(0)

        ShadowDisplayManager.changeDisplay(other, "w640dp-h360dp")
        idle(0)

        assertTrue("not told", callbacks.isEmpty())
        assertTrue(helper.isSwitchPending(window, UHD_60))
    }

    @Test
    fun theDisplaysOwnChangeIsTakenForTheSwitch() {
        helper.setPreferredDisplayModeId(window, UHD_60, false)
        idle(0)

        // A change of the display (Robolectric's changeDisplay makes another mode of it)
        listModes()
        idle(0)

        assertEquals(1, callbacks.size)
        assertEquals(0, callbacks[0]!!.modeId)
        assertFalse(helper.isSwitchPending(window, UHD_60))
    }

    @Test
    fun theSizeOfTheDefaultModeIsForgottenWhenReset() {
        // The UI drawn at 1080p on a display whose default mode is 4K
        val display: ShadowDisplay = Shadow.extract(ShadowDisplay.getDefaultDisplay())
        display.setRealWidth(1920)
        display.setRealHeight(1080)
        UhdHelper.setDefaultModeSize(Mode(0, 3840, 2160, 60f))

        UhdHelper.resetDefaultModeSize()
        // The window asking for a mode, for the next to be asked for instead (see updatePreferredDisplayModeId)
        UhdHelper.pinPreferredDisplayModeId(window, UHD_60)
        UhdHelper.updatePreferredDisplayModeId(window, UHD_24)

        assertEquals(UHD_24, window.attributes.preferredDisplayModeId)

        assertEquals("the UI's size again: 4K isn't the display's", 0f, window.attributes.preferredRefreshRate, 0f)
    }

    /**
     * The display's modes, a change of it once it's read (see ShadowDisplayManager#setSupportedModes)
     */
    private fun listModes() {
        ShadowDisplayManager.setSupportedModes(
            Display.DEFAULT_DISPLAY,
            mode(0, 3840, 2160, 60f),
            mode(UHD_60, 3840, 2160, 60f),
            mode(UHD_24, 3840, 2160, 24f),
            mode(FHD_24, 1920, 1080, 24f)
        )
    }

    private fun fireTv() {
        ShadowBuild.setModel("AFTKA")
        ShadowBuild.setManufacturer("Amazon")
    }

    private fun idle(ms: Int) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms.toLong()))
    }

    private fun findReceiver(action: String): ShadowApplication.Wrapper? {
        for (wrapper in shadowOf(RuntimeEnvironment.getApplication() as Application).registeredReceivers) {
            if (wrapper.intentFilter.hasAction(action)) {
                return wrapper
            }
        }

        return null
    }

    private fun isSent(action: String): Boolean = countSent(action) > 0

    private fun countSent(action: String): Int {
        var count = 0

        for (intent in shadowOf(RuntimeEnvironment.getApplication() as Application).broadcastIntents) {
            if (action == intent.action) {
                count++
            }
        }

        return count
    }

    private fun clearBroadcasts() {
        shadowOf(RuntimeEnvironment.getApplication() as Application).clearBroadcastIntents()
    }

    private fun mode(id: Int, width: Int, height: Int, refreshRate: Float): Display.Mode {
        val constructor = Display.Mode::class.java.getDeclaredConstructor(
            Int::class.javaPrimitiveType!!,
            Int::class.javaPrimitiveType!!,
            Int::class.javaPrimitiveType!!,
            Float::class.javaPrimitiveType!!
        )
        constructor.isAccessible = true
        return constructor.newInstance(id, width, height, refreshRate) as Display.Mode
    }

    private companion object {
        private const val UHD_60 = 1
        private const val UHD_24 = 2
        private const val FHD_24 = 3
    }
}
