package com.campsite1191.cove.view

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.lifecycle.Lifecycle
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.di.ChannelEntryPoint
import com.campsite1191.cove.di.ChannelUploadsEntryPoint
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.di.SearchEntryPoint
import com.campsite1191.cove.manager.CoveBaseActivity
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.playback.autoframerate.ModeSyncManager
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.FileHelpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import java.lang.ref.WeakReference
import java.util.Collections
import java.util.WeakHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Navigation of the app's screens. There is one activity; the screens are Navigation Compose destinations.
 * Directions come from the presenters (by view class), the single activity's navigator turns them into routes.
 */
@Singleton
class ViewManager @Inject constructor(@ApplicationContext appContext: Context) {
    /** Turns the app's view transitions into NavHost work. */
    interface ViewNavigator {
        fun open(viewClass: Class<*>, forceStart: Boolean): Boolean
        fun back(): Boolean
        fun canGoBack(): Boolean
    }

    private val context: Context = appContext
    private val stateLock = ReentrantLock()
    private var navigator: ViewNavigator? = null
    private var currentTopView: Class<*>? = null
    private var rootView: Class<*>? = null
    private var defaultTop: Class<*>? = null
    private var isMoveToBackEnabled = false
    private var isFinished = false
    private var isPlayerOnlyModeEnabled = false
    private var pendingViewMs = 0L
    private var pendingViewClass: Class<*>? = null
    private var onFinish: MutableSet<Runnable>? = null

    /**
     * After the app is finished, unless it's started again before: the cached display metrics are reset too. On the main thread,
     * where the views take them.
     */
    private val resetPresenters: Runnable = {
        CoveBaseActivity.invalidate()
    }

    fun updateNavigator(navigator: ViewNavigator?) {
        this.navigator = navigator
    }

    /** The destination shown is now [viewClass], or null between destinations. */
    fun onViewChanged(viewClass: Class<*>?) {
        currentTopView = viewClass
    }

    fun startView(viewClass: Class<*>, forceStart: Boolean) {
        // Skip starting the same screen twice to get rid of duplicate navigation
        if (!forceStart && Utils.isAppInForegroundFixed(context) && topView == viewClass) {
            return
        }

        isMoveToBackEnabled = false

        pendingViewMs = System.currentTimeMillis()
        pendingViewClass = viewClass

        if (navigator?.open(viewClass, forceStart) != true) {
            Log.e(TAG, "No navigator for view " + viewClass.simpleName)
        }
    }

    fun startView(viewClass: Class<*>) {
        startView(viewClass, false)
    }

    fun updateRoot(viewClass: Class<*>) {
        rootView = viewClass
    }

    fun startParentView(activity: Activity) {
        if (navigator?.back() == true) {
            return
        }

        if (isPlayerOnlyModeEnabled) {
            isMoveToBackEnabled = true
            safeMoveTaskToBack(activity)
        }
    }

    fun hasParentView(activity: Activity): Boolean = navigator?.canGoBack() == true

    fun startDefaultView() {
        isMoveToBackEnabled = false
        isPlayerOnlyModeEnabled = false

        startView(rootView ?: BrowseView::class.java, true)
    }

    fun blockTop(activity: Activity?) {
        defaultTop = activity?.javaClass
    }

    val blockedTop: Class<*>? get() = defaultTop

    fun enablePlayerOnlyMode(enable: Boolean) {
        // Ensure that we're not opening tube link from description dialog
        if (enable && AppDialogEntryPoint.from(context).isDialogShown()) {
            return
        }

        isPlayerOnlyModeEnabled = enable
    }

    fun isPlayerOnlyModeEnabled(): Boolean = isPlayerOnlyModeEnabled

    fun clearCaches() {
        YouTubeServiceManager.instance.invalidateCache()
        Utils.post { com.campsite1191.cove.di.MediaServiceEntryPoint.from(context).onCachesCleared() }
        deleteCacheButImages()
    }

    /**
     * The app's caches (there is no image disk cache: see MainApplication#newImageLoader)
     */
    private fun deleteCacheButImages() {
        val cacheDir = FileHelpers.getCacheDir(context)

        if (cacheDir != null) {
            FileHelpers.delete(cacheDir)
        }

        FileHelpers.deleteContent(FileHelpers.getExternalCacheDir(context))
    }

    /**
     * Finishes the app without killing it (by moves tasks to back).<br></br>
     * The app continue to run in the background.
     */
    fun properlyFinishTheApp(activity: Context) {
        if (activity is CoveBaseActivity) {
            Log.d(TAG, "Trying finish the app...")
            isMoveToBackEnabled = true // close all activities below current one
            isFinished = true

            // FIX: the mode kept after the player is the app's run's: the process outlives the exit, and the next launch switched the
            // display to the last video's mode before anything played (one after the process was ended didn't)
            ModeSyncManager.instance.clearKeptMode()

            activity.finishReally()

            PlaybackEntryPoint.from(activity).forceFinish()

            Utils.postDelayed(resetPresenters, 1_000L)
            Coroutines.runAsync({
                clearCaches()
                runOnFinish()
                isMoveToBackEnabled = false
            }, 1_000L)
        }
    }

    val topView: Class<*>?
        get() = currentTopView

    private fun safeMoveTaskToBack(activity: Activity) {
        try {
            activity.moveTaskToBack(true)
        } catch (e: NullPointerException) {
            Log.e(TAG, "Error when moving task to back: " + e.message)
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Error when moving task to back: " + e.message)
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Error when moving task to back: " + e.message)
        }
    }

    fun isFinished(): Boolean = isFinished

    fun isNewViewPending(): Boolean = System.currentTimeMillis() - pendingViewMs < 1_000

    fun isViewPending(viewClass: Class<*>): Boolean = isNewViewPending() && pendingViewClass == viewClass

    fun refreshCurrentView() {
        val topView = topView
        if (topView == BrowseView::class.java) {
            BrowseEntryPoint.from(context).refresh()
        } else if (topView == ChannelUploadsView::class.java) {
            ChannelUploadsEntryPoint.from(context).refresh()
        }
    }

    fun isVisible(view: Any?): Boolean {
        if (view == null) {
            return false
        }

        if (view is androidx.fragment.app.Fragment) {
            return view.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }

        val activity = currentActivity?.get()
        val topVisible = activity != null && !activity.isFinishing &&
            activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

        return topVisible && topPresenter?.view === view
    }

    fun isTopViewVisible(): Boolean {
        val presenter = topPresenter

        return presenter != null && isVisible(presenter.view)
    }

    val topPresenter: BasePresenter<*>?
        get() {
            val topView = topView

            return when (topView) {
                BrowseView::class.java -> BrowseEntryPoint.from(context)
                SearchView::class.java -> SearchEntryPoint.from(context)
                ChannelView::class.java -> ChannelEntryPoint.from(context)
                ChannelUploadsView::class.java -> ChannelUploadsEntryPoint.from(context)
                PlaybackView::class.java -> PlaybackEntryPoint.from(context)
                else -> null
            }
        }

    fun isPlayerInForeground(): Boolean = Utils.isAppInForegroundFixed(context) && topView == PlaybackView::class.java

    fun moveAppToForeground() {
        if (!Utils.isAppInForegroundFixed(context)) {
            startView(BrowseView::class.java)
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

        stateLock.withLock { onFinish?.clear() }
    }

    fun addOnFinish(onFinish: Runnable) {
        stateLock.withLock {
            val current = this.onFinish ?: Collections.newSetFromMap(WeakHashMap<Runnable, Boolean>()).also { this.onFinish = it }

            current.add(onFinish)
        }
    }

    private fun runOnFinish() {
        val callbacks = stateLock.withLock { onFinish?.toList() } ?: return

        callbacks.forEach { it.run() }
    }

    fun attachActivity(activity: CoveBaseActivity) {
        currentActivity = WeakReference(activity)
        currentActivityLifecycle = WeakReference(activity)
    }

    fun detachActivity(activity: CoveBaseActivity) {
        if (currentActivity?.get() === activity) {
            currentActivity = null
        }
    }

    companion object {
        private const val TAG = "ViewManager"
        private var currentActivity: WeakReference<CoveBaseActivity>? = null
        private var currentActivityLifecycle: WeakReference<CoveBaseActivity>? = null

        fun getHostActivity(view: Any?): CoveBaseActivity? {
            return currentActivity?.get()
        }
    }
}
