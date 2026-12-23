package com.campsite1191.cove.manager

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.util.DisplayMetrics
import android.util.Log
import android.view.KeyCharacterMap.UnavailableException
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint
import com.campsite1191.cove.di.ViewManagerEntryPoint
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.KeyHelpers
import com.campsite1191.cove.view.ViewManager
import java.util.ArrayList
import java.util.Collections
import java.util.WeakHashMap

open class MotherActivity : FragmentActivity() {
    private var mLastKeyDownTime: Long = 0
    private var mEnableThrottleKeyDown = false
    private var mIsOculusQuestFixEnabled = false
    private var mIsFullscreenModeEnabled = false
    private var mIsBackPressed = false
    private var mColorSchemeId = 0
    private val mRecreateIfThemeOrLocaleChanged = Runnable { recreateIfThemeOrLocaleChanged(false) }

    /**
     * Stopped (hidden) since it was last resumed: false while it was only paused, visible behind the settings panel
     */
    private var mWasHidden = false

    // Posted, so the data classes have restored the new profile's settings before the check.
    // A field, because AppPrefs holds its listeners weakly.
    private val mOnProfileChanged = object : ProfileChangeListener {
        override fun onProfileChanged() {
            Utils.post(mRecreateIfThemeOrLocaleChanged)
        }
    }

    fun interface OnPermissions {
        fun onPermissions(requestCode: Int, permissions: Array<String>, grantResults: IntArray)
    }

    fun interface OnResult {
        fun onResult(requestCode: Int, resultCode: Int, data: Intent?)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Fixing: Only fullscreen opaque activities can request orientation (api 26)
        // NOTE: You should remove 'screenOrientation' from the manifest.
        // NOTE: Possible side effect: initDpi() won't work: "When you setRequestedOrientation() the view may be restarted"
        // if (VERSION.SDK_INT != 26) {
        //    setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        // }
        super.onCreate(savedInstanceState)

        Log.d(TAG, String.format("Starting %s...", javaClass.simpleName))

        mIsOculusQuestFixEnabled = PlayerTweaksDataEntryPoint.from(this).isOculusQuestFixEnabled()
        mIsFullscreenModeEnabled = GeneralDataEntryPoint.from(this).isFullscreenModeEnabled()

        sInstances.add(this)

        initDpi()
        initTheme()
        // Kept on while the app is used: the screensaver and the screen-off timeout are gone (see FR-008)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val mainUiData = MainUIDataEntryPoint.from(this)
        mColorSchemeId = mainUiData.colorScheme.id

        // Search Fullscreen routine inside onPause() method
        if (!mIsFullscreenModeEnabled) {
            // There's no way to do this programmatically!
            setTheme(R.style.FitSystemWindows)

            // totally disabling the translucency or any color placed on the status bar and navigation bar
            // if (Build.VERSION.SDK_INT >= 19) {
            //    Window w = getWindow();
            //    w.setFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
            // }
        }

        if (mIsOculusQuestFixEnabled && Build.VERSION.SDK_INT != 26) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
        }

        // Helpers.addFullscreenListener(this);
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        // Attempt to invoke interface method 'boolean android.app.trust.ITrustManager.isDeviceLocked(int)' on a null object reference
        // Permission Denial: starting Intent
        // IllegalStateException: exitFreeformMode: You can only go fullscreen from freeform.
        return try {
            super.dispatchTouchEvent(event)
        } catch (e: NullPointerException) {
            e.printStackTrace()
            false
        } catch (e: SecurityException) {
            e.printStackTrace()
            false
        } catch (e: IllegalStateException) {
            e.printStackTrace()
            false
        } catch (e: ArrayIndexOutOfBoundsException) {
            e.printStackTrace()
            false
        }
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event == null) { // handled
            return true
        }

        // NullPointerException: 'android.view.Window androidx.core.app.ComponentActivity.getWindow()' on a null object reference
        // IllegalArgumentException: View is not a direct child of HorizontalGridView
        // Fatal Exception: java.lang.IllegalStateException
        // android.permission.RECORD_AUDIO required for search (Android 5 mostly)
        // Fatal Exception: java.lang.SecurityException
        // Not allowed to bind to service Intent { act=android.speech.RecognitionService cmp=com.xgimi.duertts/com.baidu.duer.services.tvser
        return try {
            super.dispatchKeyEvent(event)
        } catch (e: NullPointerException) {
            e.printStackTrace()
            false
        } catch (e: IllegalArgumentException) {
            e.printStackTrace()
            false
        } catch (e: IllegalStateException) {
            e.printStackTrace()
            false
        } catch (e: SecurityException) {
            e.printStackTrace()
            false
        } catch (e: UnavailableException) {
            e.printStackTrace()
            false
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MEDIA_STOP) { // shortcut for closing PIP
            PlaybackEntryPoint.from(this).forceFinish()
            return true
        }

        val result = super.onKeyDown(keyCode, event)

        // Fix buggy G20s menu key (focus lost on key press)
        return KeyHelpers.isMenuKey(keyCode) || throttleKeyDown(keyCode) || result
    }

    /**
     * The activity of another skin takes its place (see Skins), before it starts: what it shows (e.g. the focused item) can be
     * kept for it, as before a recreation
     */
    open fun onReplaced() {
        // NOP
    }

    open fun finishReally() {
        try {
            // if (VERSION.SDK_INT >= 21 && getViewManager().getTopView() != null) { // remain root activity in recents
            //    super.finishAndRemoveTask();
            // } else {
            //    super.finish();
            // }

            // finishAndRemoveTask() must be used carefully for intermediate activities:
            // calling it right after starting a parent activity races with that
            // startActivity() call. On slower devices, task removal can complete
            // first, killing the process instead of navigating back. Use finish()
            // when returning to an existing parent — the task cleans up automatically
            // for singleInstance activities. Reserve finishAndRemoveTask() for actual
            // app exit.
            // The issue: https://github.com/yuliskov/SmartTube/issues/6010
            super.finish()
        } catch (e: Exception) {
            // TextView not attached to window manager (IllegalArgumentException)
        }
    }

    override fun onResume() {
        mIsBackPressed = false
        try {
            super.onResume()
        } catch (e: IllegalArgumentException) {
            e.printStackTrace()
        }

        // 4K fix with AFR
        applyCustomConfig()

        applyFullscreenModeIfNeeded()

        // Back on the screen, e.g. the TV woken up: checked for an update when the last check was over an hour ago

        recreateIfThemeOrLocaleChanged(true)

        mWasHidden = false
        // Switching the account (e.g. the account button on Home) changes the profile without pausing this activity
        AppPrefsEntryPoint.from(this).addListener(mOnProfileChanged)
    }

    /**
     * The theme is applied only in onCreate, so a scheme changed since then (picked in the settings or brought by
     * another account's profile) left this activity in the old colors next to new activities in the new ones.<br/>
     * Recreated in place rather than restarting the app, so the screen doesn't go blank. Activities below the top one
     * are recreated as they come back (onResume).
     *
     * @param isResumed called as it comes back (onResume), not for a profile switched under it
     */
    private fun recreateIfThemeOrLocaleChanged(isResumed: Boolean) {
        if (isFinishing || !isRecreatedOnThemeOrLocaleChange()) {
            return
        }

        if (!isThemeOrLocaleStale()) {
            return
        }

        showNewThemeBackground()

        if (isResumed && !mWasHidden && isRestartedInPlace() && restartInPlace()) {
            return
        }

        Log.d(TAG, String.format("Color scheme or skin changed. Recreating %s...", javaClass.simpleName))
        recreate()
    }

    /**
     * Visible behind the settings panel until it closed: recreate() would leave the screen blank for a few frames (the
     * window goes before the new one draws, Android 11). A new instance of this activity takes its place instead: the
     * screen stays as it is (the new theme's background, see showNewThemeBackground) until the new one has drawn.
     *
     * @return false when it couldn't be started (recreated then)
     */
    private fun restartInPlace(): Boolean {
        Log.d(TAG, String.format("Color scheme or skin changed. Restarting %s...", javaClass.simpleName))

        // What it shows (e.g. the focused card) is kept for the new instance, as when the activity of another skin replaces it
        onReplaced()

        val restartIntent = Intent(this, javaClass)

        intent?.extras?.let { restartIntent.putExtras(it) }

        // singleInstance: the task of this one is cleared, so a new instance is created rather than this one brought back
        restartIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

        try {
            startActivity(restartIntent)
            overridePendingTransition(0, 0)
        } catch (e: RuntimeException) { // ActivityNotFoundException, SecurityException
            Log.e(TAG, String.format("Can't restart %s: %s", javaClass.simpleName, e.message))
            return false
        }

        return true
    }

    /**
     * The window shows before the recreated activity does: it shows the background of the new theme, not the content in the
     * old colors, which would flash between the two.
     */
    private fun showNewThemeBackground() {
        // The new theme on this instance too (it's recreated next), for its window background
        val oldBackground: Drawable? = window.decorView.background
        initTheme()

        // The modern screens set the window's background themselves (see ColorScheme.apply): kept. The others: the one
        // of the new theme.
        if (window.decorView.background === oldBackground) {
            val windowAttributes = obtainStyledAttributes(intArrayOf(android.R.attr.windowBackground))
            val background = windowAttributes.getDrawable(0)
            windowAttributes.recycle()

            if (background != null) {
                window.setBackgroundDrawable(background)
            }
        }

        val content = findViewById<View>(android.R.id.content)

        content?.visibility = View.INVISIBLE
    }

    /**
     * Override for an activity a color scheme can be picked on (e.g. a settings page) to take it at once, rather than when
     * it's closed
     */
    protected open fun onThemePickedHere() {
    }

    /**
     * Override when a new instance of this activity shows the same as this one (it keeps what it shows in onReplaced): it
     * takes this one's place after the theme changed under the settings panel, rather than a recreation (see
     * restartInPlace). Others are recreated, keeping their saved state.
     */
    protected open fun isRestartedInPlace(): Boolean {
        return false
    }

    /**
     * Override to keep this activity as it is while it's visible behind the settings panel (e.g. the player and its video)
     */
    protected open fun isThemedBehindPanel(): Boolean {
        return true
    }

    /**
     * The color scheme is no longer the one this activity was created with
     */
    private fun isThemeOrLocaleStale(): Boolean {
        val mainUiData = MainUIDataEntryPoint.from(this)
        val schemeId = mainUiData.colorScheme.id

        return schemeId != mColorSchemeId
    }

    /**
     * Override to keep the activity in its old colors until it's closed, e.g. when recreating would lose what
     * it shows.
     */
    protected open fun isRecreatedOnThemeOrLocaleChange(): Boolean {
        return true
    }

    override fun onStop() {
        super.onStop()
        mWasHidden = true
    }

    override fun onPause() {
        super.onPause()

        // onResume checks the scheme again
        AppPrefsEntryPoint.from(this).removeListener(mOnProfileChanged)
        Utils.removeCallbacks(mRecreateIfThemeOrLocaleChanged)
    }

    override fun onDestroy() {
        sInstances.remove(this)

        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)

        applyCustomConfig()
    }

    protected open fun initTheme() {
        val rootThemeResId = MainUIDataEntryPoint.from(this).colorScheme.browseThemeResId
        if (rootThemeResId > 0) {
            setTheme(rootThemeResId)
        }
    }

    private fun initDpi() {
        resources.displayMetrics.setTo(getDisplayMetrics(this))
    }

    private fun getDisplayMetrics(context: Context): DisplayMetrics {
        // Don't disable caching or you will experience weird sizes on cards in video suggestions (e.g. after exit from PIP)!
        // A window of PIP or of split screen is smaller than the display: the density cached for the full screen is kept for it
        // (read again on the way out, see onResume and onConfigurationChanged).
        val cachedDisplayMetrics = sCachedDisplayMetrics
        if (cachedDisplayMetrics != null && isInMultiWindowMode) {
            return cachedDisplayMetrics
        }

        // NOTE: Don't replace with getResources().getDisplayMetrics(). Shows wrong metrics here!
        val displayMetrics = DisplayMetrics()
        windowManager.defaultDisplay.getMetrics(displayMetrics)
        val uiScale = MainUIDataEntryPoint.from(context).getUIScale()
        // Take into the account screen orientation (e.g. when running on phone)
        val widthPixels = Math.max(displayMetrics.widthPixels, displayMetrics.heightPixels)
        // The display mode may change while the app runs (e.g. the AFR resolution switch): the cached density follows it
        if (sCachedDisplayMetrics == null || sCachedWidthPixels != widthPixels || java.lang.Float.compare(sCachedUiScale, uiScale) != 0) {
            val widthRatio = DEFAULT_WIDTH / widthPixels
            val density = DEFAULT_DENSITY / widthRatio * uiScale
            displayMetrics.density = density
            displayMetrics.scaledDensity = density
            sCachedDisplayMetrics = displayMetrics
            sCachedWidthPixels = widthPixels
            sCachedUiScale = uiScale
        }

        return sCachedDisplayMetrics ?: displayMetrics
    }

    private fun applyCustomConfig() {
        // Fix sudden dpi change.
        // Could happen when screen goes off or after PIP mode.
        initDpi()
    }

    private fun applyFullscreenModeIfNeeded() {
        if (mIsFullscreenModeEnabled) {
            // Most of the fullscreen tweaks could be performed in styles but not all.
            // E.g. Hide bottom navigation bar (couldn't be done in styles).
            Helpers.makeActivityFullscreen2(this)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        mOnPermissions?.let { callbacks ->
            for (callback in callbacks) {
                callback.onPermissions(requestCode, permissions, grantResults)
            }
            callbacks.clear()
            mOnPermissions = null
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        mOnResults?.let { callbacks ->
            for (callback in callbacks) {
                callback.onResult(requestCode, resultCode, data)
            }
            callbacks.clear()
            mOnResults = null
        }
    }

    override fun onBackPressed() {
        mIsBackPressed = true
        super.onBackPressed()
        // Oculus Quest fix: back button not closing the activity
        if (mIsOculusQuestFixEnabled) {
            finish()
        }
    }

    open fun addOnPermissions(onPermissions: OnPermissions) {
        val callbacks = mOnPermissions ?: ArrayList<OnPermissions>().also { mOnPermissions = it }

        callbacks.remove(onPermissions)
        callbacks.add(onPermissions)
    }

    open fun addOnResult(onResult: OnResult) {
        val callbacks = mOnResults ?: ArrayList<OnResult>().also { mOnResults = it }

        callbacks.remove(onResult)
        callbacks.add(onResult)
    }

    /**
     * Comments focus fix<br/>
     * https://stackoverflow.com/questions/34277425/recyclerview-items-lose-focus
     */
    private fun throttleKeyDown(keyCode: Int): Boolean {
        if (mEnableThrottleKeyDown && keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            val current = System.currentTimeMillis()
            if (current - mLastKeyDownTime < 100) {
                return true
            }

            mLastKeyDownTime = current
        }

        return false
    }

    /**
     * Comments focus fix<br/>
     * https://stackoverflow.com/questions/34277425/recyclerview-items-lose-focus
     */
    open fun enableThrottleKeyDown(enable: Boolean) {
        mEnableThrottleKeyDown = enable
    }

    // @Override
    // public void setTheme(int resid) {
    //    super.setTheme(resid);
    //
    //    // No way to do this programmatically!
    //    if (!GeneralDataEntryPoint.from(this).isFullscreenModeEnabled()) {
    //        super.setTheme(R.style.FitSystemWindows);
    //    }
    // }

    protected open fun getViewManager(): ViewManager {
        return ViewManagerEntryPoint.from(this)
    }

    protected open fun getGeneralData(): GeneralData {
        return GeneralDataEntryPoint.from(this)
    }

    protected open fun getPlayerTweaksData(): PlayerTweaksData {
        return PlayerTweaksDataEntryPoint.from(this)
    }

    protected open fun getPlayerData(): PlayerData {
        return PlayerDataEntryPoint.from(this)
    }

    protected open fun getMainUIData(): MainUIData {
        return MainUIDataEntryPoint.from(this)
    }

    protected open fun getMediaServiceData(): MediaServiceData {
        return MediaServiceData.instance()
    }

    protected val isBackPressed: Boolean
        get() = mIsBackPressed

    protected fun resetBackState() {
        mIsBackPressed = false
    }

    companion object {
        private val TAG = MotherActivity::class.java.simpleName
        private const val DEFAULT_DENSITY = 2.0f // xhdpi
        private const val DEFAULT_WIDTH = 1920f // xhdpi

        // The metrics cached (see getDisplayMetrics), and what they were worked out from: the window width and the UI scale
        private var sCachedDisplayMetrics: DisplayMetrics? = null
        private var sCachedWidthPixels = -1
        private var sCachedUiScale = -1f

        // Make static in case Don't keep activities enabled in Developer settings
        // The activities alive, so the one behind the settings panel takes a picked theme at once (see onThemePicked)
        private val sInstances: MutableSet<MotherActivity> = Collections.newSetFromMap(WeakHashMap<MotherActivity, Boolean>())
        private var mOnPermissions: MutableList<OnPermissions>? = null
        private var mOnResults: MutableList<OnResult>? = null

        /**
         * A color scheme was picked in the settings panel. The screen visible behind the panel would show its old colors once
         * the panel closes, until it's recreated: it shows the new theme's background now, behind the panel, and is recreated
         * as it comes back (onResume). Not recreated now: a relaunch under the panel shows a blank frame, and Android 11 shows
         * the panel again for a moment when going back from that screen.
         */
        @JvmStatic
        fun onThemePicked(context: Context) {
            for (activity in ArrayList(sInstances)) {
                // Started, not resumed: visible behind the panel
                if (activity.lifecycle.currentState == Lifecycle.State.STARTED && !activity.isFinishing
                    && activity.isRecreatedOnThemeOrLocaleChange() && activity.isThemedBehindPanel()
                    && activity.isThemeOrLocaleStale()
                ) {
                    Log.d(TAG, String.format("Theme picked. The new background behind the panel for %s", activity.javaClass.simpleName))
                    activity.showNewThemeBackground()
                } else if (activity.lifecycle.currentState == Lifecycle.State.RESUMED && !activity.isFinishing
                    && activity.isThemeOrLocaleStale()
                ) {
                    // The one it was picked on (e.g. a settings page)
                    activity.onThemePickedHere()
                }
            }
        }

        /**
         * An activity of this class is alive in an old skin or color scheme: it's recreated as it comes back
         */
        @JvmStatic
        fun hasStaleInstance(activityClass: Class<*>): Boolean {
            for (activity in ArrayList(sInstances)) {
                if (activity.javaClass == activityClass && !activity.isFinishing && activity.isRecreatedOnThemeOrLocaleChange()
                    && activity.isThemeOrLocaleStale()
                ) {
                    return true
                }
            }

            return false
        }

        /**
         * Use this method only upon exiting from the app.<br/>
         * Big troubles with AFR resolution switch!
         */
        @JvmStatic
        fun invalidate() {
            sCachedDisplayMetrics = null
        }

        @JvmStatic
        fun getCachedDisplayMetrics(): DisplayMetrics? {
            return sCachedDisplayMetrics
        }
    }
}
