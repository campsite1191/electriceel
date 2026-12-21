package com.campsite1191.cove.smartyoutubetv2.common.app.views

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Fragment
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.annotation.NonNull
import androidx.lifecycle.Lifecycle
import com.bumptech.glide.load.engine.cache.DiskCache
import com.campsite1191.cove.sharedutils.helpers.FileHelpers
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.misc.WeakHashSet
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.BrowsePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.ChannelPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.ChannelUploadsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SearchPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SplashPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.ModeSyncManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.MotherActivity
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import java.io.File
import java.util.Stack

class ViewManager private constructor(appContext: Context) {
    private val context: Context = appContext
    private val viewMapping: MutableMap<Class<*>, Class<out Activity>> = HashMap()
    private val parentMapping: MutableMap<Class<out Activity>, Class<out Activity>> = HashMap()
    private val activityStack = Stack<Class<out Activity>>()
    private var rootActivity: Class<out Activity>? = null
    private var defaultTop: Class<out Activity>? = null
    private var isMoveToBackEnabled = false
    private var isFinished = false
    private var isPlayerOnlyModeEnabled = false
    private var pendingActivityMs = 0L
    private var pendingActivityClass: Class<*>? = null
    private var onFinish: WeakHashSet<Runnable>? = null

    /**
     * After the app is finished, unless it's started again before: its views hold these presenters then, a new instance
     * wouldn't reach them (e.g. the sidebar not updated by Set-up sections). On the main thread, where the views take them.
     */
    private val resetPresenters = Runnable {
        SplashPresenter.unhold()
        BrowsePresenter.unhold()
        MotherActivity.invalidate()
    }

    @Suppress("UNUSED_PARAMETER")
    fun startView(viewClass: Class<*>, forceStart: Boolean) {
        // Skip starting activity twice to get rid of pausing/resuming activity cycle
        if (Utils.isAppInForegroundFixed() && topView == viewClass) {
            return
        }

        isMoveToBackEnabled = false // Essential part or new view will be pause immediately

        //if (!forceStart && doThrottle()) {
        //    Log.d(TAG, "Too many events. Skipping startView...");
        //    return;
        //}

        val activityClass = viewMapping[viewClass]

        if (activityClass != null) {
            startActivity(activityClass)
        } else {
            Log.e(TAG, "Activity not registered for view " + viewClass.simpleName)
        }
    }

    fun startView(viewClass: Class<*>) {
        startView(viewClass, false)
    }

    @JvmOverloads
    fun register(
        viewClass: Class<*>,
        activityClass: Class<out Activity>,
        parentActivityClass: Class<out Activity>? = null
    ) {
        viewMapping[viewClass] = activityClass

        if (parentActivityClass != null) {
            parentMapping[activityClass] = parentActivityClass
        }
    }

    fun unregister(viewClass: Class<*>) {
        viewMapping.remove(viewClass)
    }

    /**
     * Before the activities of another skin are registered (see Skins): a parent of the old ones would match the new ones too
     * when they extend them
     */
    fun unregisterAll() {
        viewMapping.clear()
        parentMapping.clear()
    }

    /**
     * The activities of another skin show the same views (see Skins): the ones to go back to are the new ones
     *
     * @param replacements the new activity of each old one
     */
    fun replaceActivities(replacements: Map<Class<out Activity>, Class<out Activity>>) {
        for (i in activityStack.indices) {
            val replacement = replacements[activityStack[i]]

            if (replacement != null) {
                activityStack[i] = replacement
            }
        }

        // The new one may be in the stack already
        val added = HashSet<Class<out Activity>>()
        for (i in activityStack.indices.reversed()) {
            if (!added.add(activityStack[i])) {
                activityStack.removeAt(i)
            }
        }

        val defaultTop = defaultTop
        if (defaultTop != null && replacements.containsKey(defaultTop)) {
            this.defaultTop = replacements[defaultTop]
        }
    }

    fun getActivity(viewClass: Class<*>): Class<out Activity>? = viewMapping[viewClass]

    fun getView(activityClass: Class<out Activity>): Class<*>? = Helpers.getKey(viewMapping, activityClass)

    fun getRootActivity(): Class<out Activity>? = rootActivity

    /**
     * Use carefully<br></br>
     * On running activity, this method invokes standard activity lifecycle: pause, resume etc...
     */
    fun startParentView(activity: Activity) {
        if (activity.intent != null) {
            removeTopActivity()

            var parentActivity: Class<*>? = topActivity

            if (parentActivity == null && !isPlayerOnlyModeEnabled()) {
                parentActivity = getDefaultParent(activity)
            }

            if (parentActivity == null || isPlayerOnlyModeEnabled()) {
                Log.d(TAG, "Parent activity name doesn't stored in registry. Exiting to Home...")

                isMoveToBackEnabled = true

                if (isPlayerOnlyModeEnabled()) {
                    safeMoveTaskToBack(activity)
                }
            } else {
                try {
                    Log.d(TAG, "Launching parent activity: " + parentActivity.simpleName)
                    val intent = Intent(activity, parentActivity)
                    skipStaleSnapshot(intent, parentActivity)

                    safeStartActivity(activity, intent)
                } catch (e: ActivityNotFoundException) {
                    e.printStackTrace()
                    Log.e(TAG, "Parent activity not found.")
                }
            }
        }
    }

    fun hasParentView(activity: Activity): Boolean =
        activityStack.size > 1 || getDefaultParent(activity) != null

    fun startDefaultView() {
        isMoveToBackEnabled = false
        isPlayerOnlyModeEnabled = false

        // Check that PIP window isn't closed by the user
        val lastActivity: Class<*>? = if (defaultTop != null && PlaybackPresenter.instance(context).isRunningInBackground()) {
            defaultTop
        } else if (activityStack.isNotEmpty()) {
            activityStack.peek()
        } else {
            rootActivity
        }

        Log.d(TAG, "Launching default activity: " + lastActivity?.simpleName)

        if (lastActivity != null) {
            startActivity(lastActivity)
        }
    }

    private fun startActivity(activityClass: Class<*>) {
        Log.d(TAG, "Launching activity: " + activityClass.simpleName)

        pendingActivityMs = System.currentTimeMillis()
        pendingActivityClass = activityClass

        val intent = Intent(context, activityClass)

        // Fix: Calling startActivity() from outside of an Activity  context requires the FLAG_ACTIVITY_NEW_TASK flag
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        skipStaleSnapshot(intent, activityClass)

        safeStartActivity(context, intent)
    }

    /**
     * An activity coming back in an old skin or color scheme (picked since it was hidden): Android 11 shows the screenshot of
     * its task while it comes back (taken in the old colors, e.g. Hybrid's blue for half a second before Modern's grey on the
     * Shield). An intent with extras makes it skip that screenshot (ActivityRecord#allowTaskSnapshot): the screen before
     * stays until the activity draws, in the new colors (see MotherActivity#recreateIfThemeOrLocaleChanged).
     */
    private fun skipStaleSnapshot(intent: Intent, activityClass: Class<*>) {
        if (MotherActivity.hasStaleInstance(activityClass)) {
            intent.putExtra(EXTRA_THEME_CHANGED, true)
        }
    }

    fun addTop(activity: Activity) {
        if (checkMoveViewsToBack(activity)) {
            // NOTE: Unknown purpose of commented code!

            // Maybe finish whole app?
            // Move task to back is active.
            // So finishing the activity only.
            //((MotherActivity) activity).finishReally();
            return
        }

        val activityClass = activity.javaClass

        // Open from phone's history fix. Not parent? Make the root then.
        if (parentMapping[activityClass] == null) {
            activityStack.clear()
        }

        // reorder activity
        activityStack.remove(activityClass)
        activityStack.push(activityClass)
    }

    private fun removeTopActivity() {
        if (activityStack.isNotEmpty()) {
            activityStack.pop()
        }
    }

    private val topActivity: Class<out Activity>?
        get() = if (activityStack.isNotEmpty()) activityStack.peek() else null

    fun setRoot(@NonNull rootActivity: Class<out Activity>) {
        this.rootActivity = rootActivity
    }

    private fun getDefaultParent(activity: Activity): Class<*>? {
        var parentActivity: Class<*>? = null

        for (activityClass in parentMapping.keys) {
            if (activityClass.isInstance(activity)) {
                parentActivity = parentMapping[activityClass]
            }
        }

        return parentActivity
    }

    fun blockTop(activity: Activity?) {
        defaultTop = activity?.javaClass
    }

    fun getBlockedTop(): Class<out Activity>? = defaultTop

    fun removeTop(activity: Activity) {
        activityStack.remove(activity.javaClass)
    }

    private fun checkMoveViewsToBack(activity: Activity): Boolean {
        if (isMoveToBackEnabled) {
            safeMoveTaskToBack(activity)

            return true
        }

        return false
    }

    fun enablePlayerOnlyMode(enable: Boolean) {
        // Ensure that we're not opening tube link from description dialog
        if (enable && AppDialogPresenter.instance(context).isDialogShown()) {
            return
        }

        isPlayerOnlyModeEnabled = enable
    }

    fun isPlayerOnlyModeEnabled(): Boolean = isPlayerOnlyModeEnabled

    fun clearCaches() {
        YouTubeServiceManager.instance().invalidateCache()
        // The poToken went with them: made again by the warm-up when the app is opened again (see MediaServiceManager#onCachesCleared)
        Utils.post { MediaServiceManager.instance().onCachesCleared() }
        // Note, also deletes cached flags (internal cache)
        // Note, deletes cached apks (external cache)
        deleteCacheButImages()
    }

    /**
     * The app's caches but Glide's (see GlideCachingModule, 100 MB at most): the next start shows the avatars and thumbnails from
     * it, rather than nothing till the network is up to download them again
     */
    private fun deleteCacheButImages() {
        val cacheDir = FileHelpers.getCacheDir(context)
        val files = cacheDir?.listFiles()

        if (files != null) {
            for (file in files) {
                if (DiskCache.Factory.DEFAULT_DISK_CACHE_DIR != file.name) {
                    FileHelpers.delete(file)
                }
            }
        }

        FileHelpers.deleteContent(FileHelpers.getExternalCacheDir(context))
    }

    /**
     * Finishes the app without killing it (by moves tasks to back).<br></br>
     * The app continue to run in the background.
     * @param activity this activity
     */
    fun properlyFinishTheApp(activity: Context) {
        if (activity is MotherActivity) {
            Log.d(TAG, "Trying finish the app...")
            isMoveToBackEnabled = true // close all activities below current one
            isFinished = true

            activityStack.clear()

            // FIX: the mode kept after the player is the app's run's: the process outlives the exit, and the next launch switched the
            // display to the last video's mode before anything played (one after the process was ended didn't)
            ModeSyncManager.instance().clearKeptMode()

            activity.finishReally()

            PlaybackPresenter.instance(activity).forceFinish()

            // NOTE: The device may hung (SecurityException: requires android.permission.BIND_ACCESSIBILITY_SERVICE)
            //exitToHomeScreen(); // fix open another app from the history stack

            // Fix: can't start finished app activity from history.
            // Do reset state because the app should continue to run in the background.
            // NOTE: Don't rely on MotherActivity.onDestroy() because activity can be killed silently.
            Utils.postDelayed(resetPresenters, 1_000L)
            RxHelper.runAsync({
                clearCaches()
                runOnFinish()
                isMoveToBackEnabled = false
            }, 1_000L)
        }
    }

    val topView: Class<*>?
        get() {
            val topActivity = topActivity ?: return null

            for (entry in viewMapping.entries) {
                if (entry.value == topActivity) {
                    return entry.key
                }
            }

            return null
        }

    /**
     * Fix: java.lang.NullPointerException Attempt to read from field<br></br>
     * 'com.android.server.am.TaskRecord com.android.server.am.ActivityRecord.task'<br></br>
     * on a null object reference<br></br>
     * <br></br>
     * Fix: java.lang.IllegalArgumentException<br></br>
     * View=android.widget.TextView not attached to window manager
     */
    private fun safeMoveTaskToBack(activity: Activity) {
        try {
            activity.moveTaskToBack(true)
        } catch (e: NullPointerException) {
            // Pinned stack isn't top stack (IllegalStateException)
            Log.e(TAG, String.format("Error when moving task to back: %s", e.message))
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, String.format("Error when moving task to back: %s", e.message))
        } catch (e: IllegalStateException) {
            Log.e(TAG, String.format("Error when moving task to back: %s", e.message))
        }
    }

    /**
     * Small delay to fix PIP transition bug (UI become unresponsive)
     */
    private fun safeStartActivity(context: Context, intent: Intent) {
        isFinished = false
        Utils.removeCallbacks(resetPresenters)

        if (PlaybackPresenter.instance(this.context).isEngineBlocked()) { // Android 14 no-pip fix???
            Utils.postDelayed({ safeStartActivityInt(context, intent) }, 0L) // 50 ms old val
        } else {
            safeStartActivityInt(context, intent)
        }
    }

    /**
     * Fix: java.lang.IllegalArgumentException<br></br>
     * View=android.widget.TextView not attached to window manager
     */
    private fun safeStartActivityInt(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (e: IllegalArgumentException) {
            // NPE: Attempt to write to field 'boolean com.android.server.am.ActivityStack.mConfigWillChange' on a null object reference
            Log.e(TAG, String.format("Error when starting activity: %s", e.message))
            MessageHelpers.showLongMessage(context, e.localizedMessage)
        } catch (e: ActivityNotFoundException) {
            Log.e(TAG, String.format("Error when starting activity: %s", e.message))
            MessageHelpers.showLongMessage(context, e.localizedMessage)
        } catch (e: IndexOutOfBoundsException) {
            Log.e(TAG, String.format("Error when starting activity: %s", e.message))
            MessageHelpers.showLongMessage(context, e.localizedMessage)
        } catch (e: NullPointerException) {
            Log.e(TAG, String.format("Error when starting activity: %s", e.message))
            MessageHelpers.showLongMessage(context, e.localizedMessage)
        } catch (e: SecurityException) {
            Log.e(TAG, String.format("Error when starting activity: %s", e.message))
            MessageHelpers.showLongMessage(context, e.localizedMessage)
        }
    }

    fun isFinished(): Boolean = isFinished

    //public void enableMoveToBack(boolean enable) {
    //    mIsMoveToBackEnabled = enable;
    //}

    fun isNewViewPending(): Boolean = System.currentTimeMillis() - pendingActivityMs < 1_000

    fun isViewPending(viewClass: Class<*>): Boolean =
        isNewViewPending() && viewMapping[viewClass] == pendingActivityClass

    fun refreshCurrentView() {
        val topView = topView
        if (topView == BrowseView::class.java) {
            BrowsePresenter.instance(context).refresh()
        } else if (topView == ChannelUploadsView::class.java) {
            ChannelUploadsPresenter.instance(context).refresh()
        }
    }

    fun isVisible(view: Any?): Boolean {
        if (view is Fragment) {
            return view.isVisible
        }

        if (view is androidx.fragment.app.Fragment) {
            // Proper way to check the visibility
            return view.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }

        return false
    }

    fun isTopViewVisible(): Boolean {
        val presenter = topPresenter

        return presenter != null && isVisible(presenter.view)
    }

    val topPresenter: BasePresenter<*>?
        get() {
            val topView = topView

            return when (topView) {
                BrowseView::class.java -> BrowsePresenter.instance(context)
                SearchView::class.java -> SearchPresenter.instance(context)
                ChannelView::class.java -> ChannelPresenter.instance(context)
                ChannelUploadsView::class.java -> ChannelUploadsPresenter.instance(context)
                PlaybackView::class.java -> PlaybackPresenter.instance(context)
                else -> null
            }
        }

    fun isPlayerInForeground(): Boolean =
        Utils.isAppInForegroundFixed() && topView == PlaybackView::class.java

    fun moveAppToForeground() {
        if (!Utils.isAppInForegroundFixed()) {
            startView(SplashView::class.java)
        }
    }

    fun movePlayerToForeground() {
        Utils.turnScreenOn(context)

        if (!isPlayerInForeground()) {
            startView(PlaybackView::class.java)
        }
    }

    /**
     * The app is started again (see SplashPresenter): it keeps its presenters too
     */
    fun cancelOnFinish() {
        Utils.removeCallbacks(resetPresenters)

        onFinish?.clear()
    }

    fun addOnFinish(onFinish: Runnable) {
        val current = this.onFinish ?: WeakHashSet<Runnable>().also { this.onFinish = it }

        current.add(onFinish)
    }

    private fun runOnFinish() {
        onFinish?.forEach { it.run() }
    }

    companion object {
        /**
         * Marks the intent of an activity coming back in an old theme (see skipStaleSnapshot)
         */
        private const val EXTRA_THEME_CHANGED = "theme_changed"
        private const val TAG = "ViewManager"

        @SuppressLint("StaticFieldLeak")
        private var viewManager: ViewManager? = null

        @JvmStatic
        fun instance(context: Context?): ViewManager {
            viewManager?.let { return it }

            val appContext = checkNotNull(context) { "No context" }

            return ViewManager(appContext.applicationContext).also { viewManager = it }
        }

        @JvmStatic
        fun getMotherActivity(view: Any?): MotherActivity? {
            var motherActivity: MotherActivity? = null

            if (view is Fragment) {
                val activity = view.activity
                if (activity is MotherActivity) {
                    motherActivity = activity
                }
            }

            if (view is androidx.fragment.app.Fragment) {
                val activity = view.activity
                if (activity is MotherActivity) {
                    motherActivity = activity
                }
            }

            return motherActivity
        }
    }
}
