package com.campsite1191.cove.ui

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import com.campsite1191.cove.R
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.di.ChannelEntryPoint
import com.campsite1191.cove.di.ChannelUploadsEntryPoint
import com.campsite1191.cove.di.SearchEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.playback.autoframerate.ModeSyncManager
import com.campsite1191.cove.presenter.SplashPresenter
import com.campsite1191.cove.ui.common.CoveHostActivity
import com.campsite1191.cove.ui.components.ColorScheme
import com.campsite1191.cove.ui.navigation.BrowseRoute
import com.campsite1191.cove.ui.navigation.ChannelRoute
import com.campsite1191.cove.ui.navigation.ChannelUploadsRoute
import com.campsite1191.cove.ui.navigation.CoveNavigationState
import com.campsite1191.cove.ui.navigation.CoveNavHost
import com.campsite1191.cove.ui.navigation.KeywordWordsRoute
import com.campsite1191.cove.ui.navigation.PlaybackRoute
import com.campsite1191.cove.ui.navigation.SearchRoute
import com.campsite1191.cove.ui.navigation.SettingsRoute
import com.campsite1191.cove.ui.navigation.SignInRoute
import com.campsite1191.cove.ui.navigation.WebBrowserRoute
import com.campsite1191.cove.view.AppDialogView
import com.campsite1191.cove.view.BrowseView
import com.campsite1191.cove.view.ChannelUploadsView
import com.campsite1191.cove.view.ChannelView
import com.campsite1191.cove.view.KeywordWordsView
import com.campsite1191.cove.view.PlaybackView
import com.campsite1191.cove.view.SearchView
import com.campsite1191.cove.view.SettingsCardsView
import com.campsite1191.cove.view.SignInView
import com.campsite1191.cove.view.SplashView
import com.campsite1191.cove.view.ViewManager
import com.campsite1191.cove.view.WebBrowserView
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * The app's only activity: hosts the Navigation Compose graph ([CoveNavHost]); each screen is a
 * composable destination. Presenter transitions through [ViewManager] are turned into routes.
 */
@AndroidEntryPoint
class CoveActivity :
    CoveHostActivity(),
    SplashView,
    ViewManager.ViewNavigator {
    override var newIntent: Intent? = null

    @JvmField @Inject var splashPresenterBacking: SplashPresenter? = null
    private val splashPresenter: SplashPresenter get() = requireNotNull(splashPresenterBacking)

    @JvmField @Inject var browsePresenterBacking: com.campsite1191.cove.presenter.BrowsePresenter? = null
    @JvmField @Inject var searchPresenterBacking: com.campsite1191.cove.presenter.SearchPresenter? = null
    @JvmField @Inject var channelPresenterBacking: com.campsite1191.cove.presenter.ChannelPresenter? = null

    private val navigation = CoveNavigationState()
    private var isNavigationReady = false
    private var isStartupIntentPending = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (viewManager.topView == PlaybackView::class.java) {
            ModeSyncManager.instance.unregister(this)
        }

        viewManager.attachActivity(this)
        viewManager.updateNavigator(this)

        newIntent = intent.takeIf { savedInstanceState == null }
        splashPresenter.view = this

        setContentView(
            ComposeView(this).apply {
                setContent {
                    CoveNavHost(
                        state = navigation,
                        onDestinationChanged = { viewManager.onViewChanged(it) },
                        onNavControllerCreated = { controller ->
                            navigation.navController = controller
                            Handler.createAsync(Looper.getMainLooper()).post {
                                isNavigationReady = true
                                runPendingStartupIntent()
                            }
                        }
                    )
                }
            }
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        newIntent = intent
        isStartupIntentPending = true
        navigation.onNewIntentHandler?.invoke()
        runPendingStartupIntent()
    }

    override fun onResume() {
        super.onResume()
        runPendingStartupIntent()
    }

    override fun onDestroy() {
        viewManager.detachActivity(this)
        viewManager.updateNavigator(null)
        splashPresenter.onViewDestroyed()
        super.onDestroy()
    }

    override fun isNavigationHost(): Boolean = true

    override fun finishView() {
        try {
            finish()
        } catch (e: NullPointerException) {
            e.printStackTrace()
        }
    }

    private fun runPendingStartupIntent() {
        if (!isNavigationReady || !isStartupIntentPending || isFinishing ||
            !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            return
        }

        isStartupIntentPending = false
        applyLauncherIntent(newIntent)
        splashPresenter.onViewInitialized()
    }

    /**
     * The launcher aliases keep the legacy tvQuickActions component names (see AndroidManifest).
     */
    private fun applyLauncherIntent(intent: Intent?) {
        val component = intent?.component?.className ?: return
        val simpleName = component.substringAfterLast('.')

        when (simpleName) {
            "HomeLauncherActivity" -> requireNotNull(browsePresenterBacking).selectSection(MediaGroup.TYPE_HOME)
            "NewsLauncherActivity" -> requireNotNull(browsePresenterBacking).selectSection(MediaGroup.TYPE_NEWS)
            "MusicLauncherActivity" -> requireNotNull(browsePresenterBacking).selectSection(MediaGroup.TYPE_MUSIC)
            "GamesLauncherActivity" -> requireNotNull(browsePresenterBacking).selectSection(MediaGroup.TYPE_GAMING)
            "ChannelsLauncherActivity" -> requireNotNull(browsePresenterBacking).selectSection(MediaGroup.TYPE_CHANNEL_UPLOADS)
            "SubscriptionsLauncherActivity" -> requireNotNull(browsePresenterBacking).selectSection(MediaGroup.TYPE_SUBSCRIPTIONS)
            "HistoryLauncherActivity" -> requireNotNull(browsePresenterBacking).selectSection(MediaGroup.TYPE_HISTORY)
            "PlaylistsLauncherActivity" -> requireNotNull(browsePresenterBacking).selectSection(MediaGroup.TYPE_USER_PLAYLISTS)
            "SearchLauncherActivity" -> requireNotNull(searchPresenterBacking).startSearch(null)
        }
    }

    override fun initTheme() {
        setTheme(R.style.Theme_Cove)
        ColorScheme.apply(this)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val dialog = navigation.dialogHandle
        if (dialog != null) {
            return super.dispatchKeyEvent(event)
        }
        val handle = navigation.destinationHandle
        if (handle != null) {
            if (handle.onKeyEvent(event)) return true
            if (event.action == KeyEvent.ACTION_DOWN && handle.onKeyDown(event.keyCode)) return true
        }

        return super.dispatchKeyEvent(event)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        navigation.dialogHandle ?: navigation.destinationHandle?.onTouchEvent(event)
        return super.dispatchTouchEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (navigation.dialogHandle == null && navigation.destinationHandle?.onGenericMotionEvent(event) == true) {
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onBackPressed() {
        val dialog = navigation.dialogHandle
        if (dialog != null && dialog.onBackPressed()) {
            return
        }
        val handle = navigation.destinationHandle
        if (handle != null && handle.onBackPressed()) {
            return
        }

        val controller = navigation.navController
        if (controller != null && controller.previousBackStackEntry != null) {
            controller.popBackStack()
            return
        }

        super.onBackPressed()
    }

    // ViewManager.ViewNavigator

    override fun open(viewClass: Class<*>, forceStart: Boolean): Boolean {
        val controller = navigation.navController ?: return false
        val route: Any = when (viewClass) {
            BrowseView::class.java -> BrowseRoute
            SearchView::class.java -> SearchRoute
            ChannelView::class.java -> ChannelRoute(requireNotNull(channelPresenterBacking).channelIdProp)
            ChannelUploadsView::class.java -> ChannelUploadsRoute()
            SettingsCardsView::class.java -> SettingsRoute()
            SignInView::class.java -> SignInRoute
            KeywordWordsView::class.java -> KeywordWordsRoute
            WebBrowserView::class.java -> WebBrowserRoute
            PlaybackView::class.java -> PlaybackRoute
            AppDialogView::class.java -> return true
            else -> return false
        }

        if (viewClass == BrowseView::class.java) {
            if (!controller.popBackStack(BrowseRoute, false)) {
                controller.navigate(BrowseRoute) { launchSingleTop = true }
            }
            return true
        }

        if (controller.currentDestination?.hasRoute(route::class) == true) {
            return true
        }

        controller.navigate(route) { launchSingleTop = true }
        return true
    }

    override fun back(): Boolean {
        val controller = navigation.navController ?: return false
        if (controller.previousBackStackEntry == null) {
            return false
        }

        return controller.popBackStack()
    }

    override fun canGoBack(): Boolean = navigation.navController?.previousBackStackEntry != null
}
