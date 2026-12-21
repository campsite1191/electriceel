package com.campsite1191.cove.ui.common

import android.annotation.SuppressLint
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.WindowManager
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SearchPresenter
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.ModeSyncManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.MotherActivity
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GeneralData
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.ui.common.keyhandler.DoubleBackManager2
import com.campsite1191.cove.ui.playback.PlaybackActivity
import com.campsite1191.cove.ui.search.tags.SearchTagsActivity

/**
 * This parent class contains common methods that run in every activity such as search.
 */
abstract class LeanbackActivity : MotherActivity() {
    private lateinit var backgroundManager: UriBackgroundManager
    private lateinit var modeSyncManager: ModeSyncManager
    private lateinit var doubleBackManager: DoubleBackManager2
    private val onFinish = Runnable { Utils.forceFinishTheApp(this) }
    private val restoreWindowFocus = Runnable { restoreWindowFocusIfLost() }
    private val makeWindowFocusable = Runnable {
        window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        backgroundManager = UriBackgroundManager(this)
        modeSyncManager = ModeSyncManager.instance()
        if (this is PlaybackActivity) {
            // Starts on the mode kept, if any: the AFR's from then on
            modeSyncManager.startPlayer(this)
        } else {
            // Asks for the video's mode kept after the player, if any. Not the player: its mode is the AFR's.
            modeSyncManager.register(this)
        }
        doubleBackManager = DoubleBackManager2(this)
    }

    override fun onSearchRequested(): Boolean {
        SearchPresenter.instance(this).startSearch(null)
        return true
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        Log.d(TAG, event.toString())

        return super.dispatchKeyEvent(event)
    }

    fun getBackgroundManager(): UriBackgroundManager {
        return backgroundManager
    }

    override fun onStart() {
        super.onStart()

        backgroundManager.onStart()
    }

    override fun onResume() {
        super.onResume()

        // PIP fix: While entering/exiting PIP mode only Pause/Resume is called

        // Replaced by the activity of another skin (see Skins)
        if (!isFinishing) {
            getViewManager().addTop(this)
        }

        Utils.postDelayed(restoreWindowFocus, WINDOW_FOCUS_CHECK_MS)
    }

    override fun onPause() {
        super.onPause()

        Utils.removeCallbacks(restoreWindowFocus)
    }

    /**
     * A link opened over this activity starts the splash in its own task, which hands straight back here (singleInstance).
     * WindowManager may drop the focus during that hop and never give it back (seen on Android 14): the activity shows,
     * but every key times out into an ANR ("does not have a focused window"). Changing the focusability of the window
     * makes WindowManager look for the focus again.
     */
    private fun restoreWindowFocusIfLost() {
        if (isFinishing || hasWindowFocus()) {
            return
        }

        Log.d(TAG, String.format("%s has no window focus. Making WindowManager look for it again...", javaClass.simpleName))

        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        Utils.postDelayed(makeWindowFocusable, UNFOCUSABLE_MS)
    }

    override fun onStop() {
        super.onStop()
        backgroundManager.onStop()
    }

    override fun onDestroy() {
        super.onDestroy()
        backgroundManager.onDestroy()
        modeSyncManager.unregister(this)
    }

    override fun finish() {
        // user pressed back key
        if (!getViewManager().hasParentView(this)) {
            when (getGeneralData().appExitShortcut) {
                GeneralData.EXIT_DOUBLE_BACK -> doubleBackManager.enableDoubleBackExit(Runnable { finishTheApp() })
                GeneralData.EXIT_SINGLE_BACK -> finishTheApp()
            }
        } else if (this is PlaybackActivity) {
            when (getGeneralData().playerExitShortcut) {
                GeneralData.EXIT_DOUBLE_BACK -> doubleBackManager.enableDoubleBackExit(Runnable { finishReally() })
                GeneralData.EXIT_SINGLE_BACK -> finishReally()
            }
        } else if (isSearchScreen()) {
            when (getGeneralData().searchExitShortcut) {
                GeneralData.EXIT_DOUBLE_BACK -> doubleBackManager.enableDoubleBackExit(Runnable { finishReally() })
                GeneralData.EXIT_SINGLE_BACK -> finishReally()
            }
        } else {
            finishReally()
        }
    }

    /**
     * Search screens share the search exit shortcut.
     */
    protected open fun isSearchScreen(): Boolean {
        return this is SearchTagsActivity
    }

    override fun finishReally() {
        // Mandatory line. Fix un-proper view order (especially for playback view).
        getViewManager().startParentView(this)
        super.finishReally()
    }

    private fun finishTheApp() {
        getViewManager().addOnFinish(onFinish)

        Utils.properlyFinishTheApp(this)
    }

    private companion object {
        private val TAG = LeanbackActivity::class.java.simpleName
        // A normal resume has the focus within ~0.6s (after a dialog closes), a key waits 5s before an ANR
        private const val WINDOW_FOCUS_CHECK_MS = 1_000L
        // Several frames, so the window gets laid out unfocusable before it's made focusable again
        private const val UNFOCUSABLE_MS = 100L
    }
}
