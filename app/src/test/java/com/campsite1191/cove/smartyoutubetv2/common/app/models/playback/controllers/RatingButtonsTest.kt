package com.campsite1191.cove.playback.models.controllers

import com.campsite1191.cove.R
import com.campsite1191.cove.playback.models.manager.PlayerUI
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.PlaybackView
import java.lang.reflect.Proxy
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The like and dislike buttons change only with a rating sent: pressed before the video's metadata came, nothing is sent, and the
 * button doesn't show a rating YouTube never got. The remapped like key tells what the press did by the button (see
 * PlayerKeyTranslator).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class RatingButtonsTest {
    @After
    fun tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun likeBeforeTheMetadata_leavesTheButton() {
        val controller = TestController()

        controller.onButtonClicked(R.id.action_thumbs_up, PlayerUI.BUTTON_OFF)

        assertFalse(controller.buttonStates.containsKey(R.id.action_thumbs_up))
    }

    @Test
    fun dislikeBeforeTheMetadata_leavesTheButton() {
        val controller = TestController()

        controller.onButtonClicked(R.id.action_thumbs_down, PlayerUI.BUTTON_OFF)

        assertFalse(controller.buttonStates.containsKey(R.id.action_thumbs_down))
    }

    @Test
    fun removingALikeBeforeTheMetadata_leavesTheButton() {
        val controller = TestController()

        controller.onButtonClicked(R.id.action_thumbs_up, PlayerUI.BUTTON_ON)

        assertFalse(controller.buttonStates.containsKey(R.id.action_thumbs_up))
    }

    private class TestController : PlayerUIController() {
        /**
         * The button states set. Every other call of the player returns the defaults (false, 0, null).
         */
        val buttonStates = HashMap<Int, Int>()
        private val player: PlaybackView = Proxy.newProxyInstance(
            PlaybackView::class.java.classLoader, arrayOf<Class<*>>(PlaybackView::class.java)
        ) { _, method, args ->
            if ("setButtonState" == method.name) {
                buttonStates[args[0] as Int] = args[1] as Int
            }

            when (method.returnType) {
                Boolean::class.javaPrimitiveType -> false
                Int::class.javaPrimitiveType -> 0
                Long::class.javaPrimitiveType -> 0L
                Float::class.javaPrimitiveType -> 0f
                Double::class.javaPrimitiveType -> 0.0
                else -> null
            }
        } as PlaybackView

        init {
            setAltContext(RuntimeEnvironment.getApplication())
        }

        override fun getPlayer(): PlaybackView {
            return player
        }
    }
}
