package com.liskovsoft.smartyoutubetv2.tv.ui.playback

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerEngine
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData
import com.liskovsoft.smartyoutubetv2.common.utils.Utils
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity

/**
 * Loads PlaybackFragment and delegates input from a game controller.
 *
 * For more information on game controller capabilities with leanback, review the
 * [docs](https://developer.android.com/training/game-controllers/controller-input.html).
 */
open class PlaybackActivity : LeanbackActivity() {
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
        setContentView(getContentLayoutId())
        val fragment = supportFragmentManager.findFragmentByTag(getString(R.string.playback_tag))
        if (fragment is PlaybackFragment) {
            playbackFragment = fragment
        }
    }

    /**
     * Layout that hosts the playback fragment.
     */
    protected open fun getContentLayoutId(): Int {
        return R.layout.fragment_playback
    }

    override fun initTheme() {
        val playerThemeResId = MainUIData.instance(this).getColorScheme().playerThemeResId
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
                playbackFragment!!.skipToNext()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_L1 -> {
                playbackFragment!!.skipToPrevious()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_L2 -> {
                playbackFragment!!.rewind()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_R2 -> {
                playbackFragment!!.fastForward()
                return true
            }
        }

        return super.onKeyDown(keyCode, event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        // This method will handle gamepad events.
        if (event.getAxisValue(MotionEvent.AXIS_LTRIGGER) > GAMEPAD_TRIGGER_INTENSITY_ON
            && !gamepadTriggerPressed
        ) {
            playbackFragment!!.rewind()
            gamepadTriggerPressed = true
        } else if (event.getAxisValue(MotionEvent.AXIS_RTRIGGER) > GAMEPAD_TRIGGER_INTENSITY_ON
            && !gamepadTriggerPressed
        ) {
            playbackFragment!!.fastForward()
            gamepadTriggerPressed = true
        } else if (event.getAxisValue(MotionEvent.AXIS_LTRIGGER) < GAMEPAD_TRIGGER_INTENSITY_OFF
            && event.getAxisValue(MotionEvent.AXIS_RTRIGGER) < GAMEPAD_TRIGGER_INTENSITY_OFF
        ) {
            gamepadTriggerPressed = false
        } else if ((event.source and InputDevice.SOURCE_CLASS_POINTER) != 0 && event.action == MotionEvent.ACTION_SCROLL) {
            // mouse wheel handling
            Utils.volumeUp(this, getPlaybackView(), event.getAxisValue(MotionEvent.AXIS_VSCROLL) < 0.0f)
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    /**
     * BACK pressed, PIP player's button pressed
     */
    override fun finish() {
        Log.d(TAG, "Finishing activity...")

        //if (isBackgroundBackEnabled()) {
        //    mPlaybackFragment.blockEngine(true);
        //}

        // NOTE: When exiting PIP mode onPause is called immediately after onResume

        // Also, avoid enter pip on stop!
        // More info: https://developer.android.com/guide/topics/ui/picture-in-picture#continuing_playback

        if (doNotDestroy()) {
            playbackFragment!!.blockEngine(true)
            // Ensure to opening this activity when the user is returning to the app
            getViewManager().blockTop(this)
            getViewManager().startParentView(this)
        } else {
            if (getPlayerTweaksData().isKeepFinishedActivityEnabled()) {
                //moveTaskToBack(true); // Don't do this or you'll have problems when player overlaps other apps (e.g. casting)
                getViewManager().startParentView(this)

                // Player with TextureView keeps running in background because onStop() fired with huge delay (~5sec).
                playbackFragment!!.maybeReleasePlayer(null)
            } else {
                super.finish()
            }
        }
    }

    override fun finishReally() {
        super.finishReally()

        playbackFragment!!.onFinish()
    }

    override fun onPause() {
        val hasDialogBug = AppDialogPresenter.instance(this).isDialogShown() && Build.VERSION.SDK_INT <= 23
        val isScreenOff = getPlayerData().getBackgroundMode() != PlayerData.BACKGROUND_MODE_DEFAULT && Utils.isHardScreenOff(this)

        if (hasDialogBug || isScreenOff) {
            playbackFragment!!.blockEngine(true)
        }

        // Run the code before the contained fragment
        super.onPause()
    }

    @Suppress("DEPRECATION")
    private fun enterBackgroundPlayMode() {
        if (Build.VERSION.SDK_INT >= 21 && Build.VERSION.SDK_INT < 26) {
            if (Build.VERSION.SDK_INT == 21) {
                // Playback pause fix?
                playbackFragment!!.showOverlay(true)
            }

            if (playbackFragment!!.isPlaying()) {
                // Argument equals true to notify the system that the activity
                // wishes to be visible behind other translucent activities
                if (!requestVisibleBehind(true)) {
                    // App-specific method to stop playback and release resources
                    // because call to requestVisibleBehind(true) failed
                    playbackFragment!!.onDestroy()
                }
            } else {
                // Argument equals false because the activity is not playing
                requestVisibleBehind(false)
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onVisibleBehindCanceled() {
        // App-specific method to stop playback and release resources
        playbackFragment!!.onDestroy()
        super.onVisibleBehindCanceled()
    }

    /**
     * HOME or BACK pressed
     */
    public override fun onUserLeaveHint() {
        // Check that user not open dialog/search activity instead of really leaving the activity
        // Activity may be overlapped by the dialog, back is pressed or new view started
        if (isBackPressed() || isFinishing || getViewManager().isNewViewPending() || getGeneralData().getBackgroundPlaybackShortcut() == GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_BACK) {
            return
        }

        when (getPlayerData().getBackgroundMode()) {
            PlayerData.BACKGROUND_MODE_PLAY_BEHIND -> {
                enterBackgroundPlayMode()
                // Do we need to do something additional when running Play Behind?
            }
            PlayerData.BACKGROUND_MODE_SOUND -> {
                if (doNotDestroy()) {
                    // Ensure to continue a playback
                    playbackFragment!!.blockEngine(true)
                    getViewManager().blockTop(this)
                    //getViewManager().enableMoveToBack(true);
                }
            }
        }
    }

    fun getPlaybackView(): PlaybackView? {
        return playbackFragment
    }

    private fun isEngineBlocked(): Boolean {
        return playbackFragment != null && playbackFragment!!.isEngineBlocked()
    }

    private fun doNotDestroy(): Boolean {
        return getPlayerData().getBackgroundMode() == PlayerEngine.BACKGROUND_MODE_SOUND || isEngineBlocked()
    }

    //private boolean isBackgroundBackEnabled() {
    //    return getGeneralData().getBackgroundPlaybackShortcut() == GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_BACK ||
    //            getGeneralData().getBackgroundPlaybackShortcut() == GeneralData.BACKGROUND_PLAYBACK_SHORTCUT_HOME_BACK;
    //}

    override fun isThemedBehindPanel(): Boolean {
        // The video stays visible under the open settings: the new theme once they're closed
        return false
    }
}
