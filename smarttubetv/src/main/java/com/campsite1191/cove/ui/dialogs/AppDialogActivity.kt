package com.campsite1191.cove.ui.dialogs

import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.fragment.app.Fragment
import com.campsite1191.cove.R
import com.campsite1191.cove.sharedutils.helpers.KeyHelpers
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.AppDialogView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.PlaybackView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ViewManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.MotherActivity
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MainUIData
import com.campsite1191.cove.ui.playback.PlaybackActivity

open class AppDialogActivity : MotherActivity() {
    private var fragment: AppDialogView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        fragment = onCreateDialogView()
    }

    /**
     * Sets the content and returns the view that renders the dialog.
     */
    protected open fun onCreateDialogView(): AppDialogView? {
        setContentView(R.layout.fragment_app_settings)
        // Can't use getSupportFragmentManager because AppDialogFragment isn't subclass of androidx fragment
        return fragmentManager.findFragmentById(R.id.app_settings_fragment) as AppDialogFragment?
    }

    override fun initTheme() {
        super.initTheme()
        val settingsThemeResId = MainUIData.instance(this).colorScheme.settingsThemeResId
        if (settingsThemeResId > 0) {
            setTheme(settingsThemeResId)
        }
    }

    override fun isRecreatedOnThemeOrLocaleChange(): Boolean {
        // The destroyed fragment clears the dialog's data (AppDialogPresenter.onViewDestroyed), so it would come back empty.
        // The dialog keeps the old colors and language until it's closed, then the activity below it is recreated.
        return false
    }

    private fun setupActivity() {
        // Fix crash in AppSettingsActivity: "Only fullscreen opaque activities can request orientation"
        // Error happen only on Android O (api 26) when you set "portrait" orientation in manifest
        // So, to fix the problem, set orientation here instead of manifest
        // More info: https://stackoverflow.com/questions/48072438/java-lang-illegalstateexception-only-fullscreen-opaque-activities-can-request-o
        if (Build.VERSION.SDK_INT != 26) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        //if (KeyHelpers.isConfirmKey(event.getKeyCode()) && !event.isLongPress()) {
        //    return true;
        //}

        if (handleNavigation(event)) {
            return true
        }

        return super.dispatchKeyEvent(event)
    }

    protected open fun handleNavigation(event: KeyEvent?): Boolean {
        if (event == null) {
            return false
        }

        val fragment = fragment!!

        // Toggle dialog
        if (!fragment.isOverlay && (KeyHelpers.isLeftRightKey(event.keyCode) || KeyHelpers.isMenuKey(event.keyCode))) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                finish()
            }
            return true
        }

        // Notification dialog type. Imitate notification behavior.
        if (fragment.isOverlay && (KeyHelpers.isNavigationKey(event.keyCode) || KeyHelpers.isMenuKey(event.keyCode))) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                finish()
            }
            val view = PlaybackPresenter.instance(this).getView()
            if (view is Fragment) {
                val activity = view.activity
                activity?.dispatchKeyEvent(event)
            }
            return true
        }

        return false
    }

    override fun finish() {
        // NOTE: Fragment's onDestroy/onDestroyView are not reliable way to catch dialog finish
        Log.d(TAG, "Dialog finish")
        val fragment = fragment
        if (fragment != null) { // fragment isn't created yet (expandable = true)
            // Fix touchscreen/mouse DPAD emulation on API 28+
            // The bug on API 28+ when using touchscreen/mouse to traverse nested dialog categories.
            // In this case the back gesture closes dialog instead of return to the previous category.
            // Cause: touchscreen/mouse input flips the view hierarchy into touch mode, which back-handling
            // treats differently than real D-pad input.
            if (isBackPressed && fragment.canGoBack()) {
                fragment.goBack()
                // No additional event like onResume is fired, so we should reset the state explicitly
                resetBackState()
                return
            }

            AppDialogPresenter.instance(this).onFinish()
        }

        // Destroy dialog when BACK is pressed. NoHistory isn't reliable if combined with singleInstance
        finishReally()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()

        // Respect PIP mode
        if (ViewManager.instance(this).topView == PlaybackView::class.java &&
            PlaybackPresenter.instance(this).getContext() is PlaybackActivity
        ) {
            (PlaybackPresenter.instance(this).getContext() as PlaybackActivity).onUserLeaveHint()
        }

        finish()
    }

    private companion object {
        private val TAG = AppDialogActivity::class.java.simpleName
    }
}
