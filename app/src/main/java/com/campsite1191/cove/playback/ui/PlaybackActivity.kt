package com.campsite1191.cove.playback.ui

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.playback.models.manager.PlayerConstants
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.ui.common.LeanbackActivity
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.PlaybackView
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Loads PlaybackFragment and delegates input from a game controller.
 *
 * For more information on game controller capabilities with leanback, review the
 * [docs](https://developer.android.com/training/game-controllers/controller-input.html).
 */
@AndroidEntryPoint
open class PlaybackActivity : LeanbackActivity() {
    @JvmField @Inject var appDialogPresenterBacking: AppDialogPresenter? = null
    private val appDialogPresenter: AppDialogPresenter get() = requireNotNull(appDialogPresenterBacking)

    @JvmField @Inject var playerTweaksDataValueBacking: PlayerTweaksData? = null
    private val playerTweaksDataValue: PlayerTweaksData get() = requireNotNull(playerTweaksDataValueBacking)

    override val playerTweaksData: PlayerTweaksData get() = playerTweaksDataValue
    private companion object {
        private val TAG = PlaybackActivity::class.java.simpleName
        private const val GAMEPAD_TRIGGER_INTENSITY_ON = 0.5f

        // Off-condition slightly smaller for button debouncing.
        private const val GAMEPAD_TRIGGER_INTENSITY_OFF = 0.45f
    }

    private var gamepadTriggerPressed = false
    private var playbackFragment: PlaybackFragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(contentLayoutId)
        val fragment = supportFragmentManager.findFragmentByTag(getString(R.string.playback_tag))
        if (fragment is PlaybackFragment) {
            playbackFragment = fragment
        }
    }

    /**
     * Layout that hosts the playback fragment.
     */
    protected open val contentLayoutId: Int get() = R.layout.fragment_playback

    override fun initTheme() {
        val playerThemeResId = mainUIData.colorScheme.playerThemeResId
        if (playerThemeResId > 0) {
            setTheme(playerThemeResId)
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (dispatchCardKey(event)) {
            return true
        }

        playbackFragment?.onDispatchKeyEvent(event)

        return super.dispatchKeyEvent(event)
    }

    /**
     * The keys of the cards over the video (the end screen's, an info card's teaser), before the player's and the key translator's (see
     * PlaybackFragment#dispatchCardKey)
     *
     * @return true if consumed
     */
    protected open fun dispatchCardKey(event: KeyEvent): Boolean {
        val fragment = playbackFragment
        if (fragment == null || !fragment.dispatchCardKey(event)) {
            return false
        }

        return true
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        playbackFragment?.onDispatchTouchEvent(event)

        return super.dispatchTouchEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        playbackFragment?.onDispatchGenericMotionEvent(event)

        return super.dispatchGenericMotionEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_R1 -> {
                requireNotNull(playbackFragment).skipToNext()
                return true
            }

            KeyEvent.KEYCODE_BUTTON_L1 -> {
                requireNotNull(playbackFragment).skipToPrevious()
                return true
            }

            KeyEvent.KEYCODE_BUTTON_L2 -> {
                requireNotNull(playbackFragment).rewind()
                return true
            }

            KeyEvent.KEYCODE_BUTTON_R2 -> {
                requireNotNull(playbackFragment).fastForward()
                return true
            }
        }

        return super.onKeyDown(keyCode, event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        // This method will handle gamepad events.
        if (event.getAxisValue(MotionEvent.AXIS_LTRIGGER) > GAMEPAD_TRIGGER_INTENSITY_ON &&
            !gamepadTriggerPressed
        ) {
            requireNotNull(playbackFragment).rewind()
            gamepadTriggerPressed = true
        } else if (event.getAxisValue(MotionEvent.AXIS_RTRIGGER) > GAMEPAD_TRIGGER_INTENSITY_ON &&
            !gamepadTriggerPressed
        ) {
            requireNotNull(playbackFragment).fastForward()
            gamepadTriggerPressed = true
        } else if (event.getAxisValue(MotionEvent.AXIS_LTRIGGER) < GAMEPAD_TRIGGER_INTENSITY_OFF &&
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER) < GAMEPAD_TRIGGER_INTENSITY_OFF
        ) {
            gamepadTriggerPressed = false
        } else if ((event.source and InputDevice.SOURCE_CLASS_POINTER) != 0 && event.action == MotionEvent.ACTION_SCROLL) {
            // mouse wheel handling
            Utils.volumeUp(this, playbackView, event.getAxisValue(MotionEvent.AXIS_VSCROLL) < 0.0f)
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    /**
     * BACK pressed, PIP player's button pressed
     */
    override fun finish() {
        Log.d(TAG, "Finishing activity...")

        // if (isBackgroundBackEnabled()) {
        //    mPlaybackFragment.blockEngine(true);
        // }

        // NOTE: When exiting PIP mode onPause is called immediately after onResume

        // Also, avoid enter pip on stop!
        // More info: https://developer.android.com/guide/topics/ui/picture-in-picture#continuing_playback

        if (doNotDestroy()) {
            requireNotNull(playbackFragment).blockEngine(true)
            // Ensure to opening this activity when the user is returning to the app
            viewManager.blockTop(this)
            viewManager.startParentView(this)
        } else {
            if (playerTweaksData.isKeepFinishedActivityEnabled) {
                // moveTaskToBack(true); // Don't do this or you'll have problems when player overlaps other apps (e.g. casting)
                viewManager.startParentView(this)

                // Player with TextureView keeps running in background because onStop() fired with huge delay (~5sec).
                requireNotNull(playbackFragment).maybeReleasePlayer()
            } else {
                super.finish()
            }
        }
    }

    override fun finishReally() {
        super.finishReally()

        requireNotNull(playbackFragment).onFinish()
    }

    override fun onPause() {
        val isScreenOff = playerData.backgroundMode != PlayerConstants.BACKGROUND_MODE_DEFAULT && Utils.isHardScreenOff(this)

        if (isScreenOff) {
            requireNotNull(playbackFragment).blockEngine(true)
        }

        // Run the code before the contained fragment
        super.onPause()
    }

    @Suppress("DEPRECATION")
    override fun onVisibleBehindCanceled() {
        // App-specific method to stop playback and release resources
        requireNotNull(playbackFragment).onDestroy()
        super.onVisibleBehindCanceled()
    }

    /**
     * HOME or BACK pressed
     */
    public override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Check that user not open dialog/search activity instead of really leaving the activity
        // Activity may be overlapped by the dialog, back is pressed or new view started
        if (isBackPressed || isFinishing || viewManager.isNewViewPending() || generalData.backgroundPlaybackShortcut == GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_BACK) {
            return
        }

        when (playerData.backgroundMode) {
            PlayerConstants.BACKGROUND_MODE_PLAY_BEHIND -> {
                // Do we need to do something additional when running Play Behind?
            }

            PlayerConstants.BACKGROUND_MODE_SOUND -> {
                if (doNotDestroy()) {
                    // Ensure to continue a playback
                    requireNotNull(playbackFragment).blockEngine(true)
                    viewManager.blockTop(this)
                    // getViewManager().enableMoveToBack(true);
                }
            }
        }
    }

    val playbackView: PlaybackView? get() = playbackFragment

    private fun isEngineBlocked(): Boolean = playbackFragment != null && requireNotNull(playbackFragment).isEngineBlocked()

    private fun doNotDestroy(): Boolean = playerData.backgroundMode == PlayerConstants.BACKGROUND_MODE_SOUND || isEngineBlocked()

    // private boolean isBackgroundBackEnabled() {
    //    return getGeneralData().getBackgroundPlaybackShortcut() == GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_BACK ||
    //            getGeneralData().getBackgroundPlaybackShortcut() == GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_HOME_BACK;
    // }

    override fun isThemedBehindPanel(): Boolean {
        // The video stays visible under the open settings: the new theme once they're closed
        return false
    }
}
