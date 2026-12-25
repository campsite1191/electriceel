package com.campsite1191.cove.ui.modern.browse

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import com.campsite1191.cove.R
import com.campsite1191.cove.browse.ui.keywords.KeywordWordsFragment
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.playback.autoframerate.ModeSyncManager
import com.campsite1191.cove.presenter.SplashPresenter
import com.campsite1191.cove.ui.common.LeanbackActivity
import com.campsite1191.cove.ui.common.keyhandler.DoubleBackManager
import com.campsite1191.cove.ui.modern.channel.ChannelFragment
import com.campsite1191.cove.ui.modern.channel.ChannelUploadsFragment
import com.campsite1191.cove.ui.modern.common.ColorScheme
import com.campsite1191.cove.ui.modern.search.SearchFragment
import com.campsite1191.cove.ui.modern.settings.SettingsCardsFragment
import com.campsite1191.cove.ui.navigation.BROWSE_FRAGMENT_TAG
import com.campsite1191.cove.ui.navigation.BrowseRoute
import com.campsite1191.cove.ui.navigation.CHANNEL_FRAGMENT_TAG
import com.campsite1191.cove.ui.navigation.CHANNEL_UPLOADS_FRAGMENT_TAG
import com.campsite1191.cove.ui.navigation.ChannelRoute
import com.campsite1191.cove.ui.navigation.ChannelUploadsRoute
import com.campsite1191.cove.ui.navigation.CoveNavHost
import com.campsite1191.cove.ui.navigation.KEYWORD_WORDS_FRAGMENT_TAG
import com.campsite1191.cove.ui.navigation.KeywordWordsRoute
import com.campsite1191.cove.ui.navigation.SEARCH_FRAGMENT_TAG
import com.campsite1191.cove.ui.navigation.SETTINGS_FRAGMENT_TAG
import com.campsite1191.cove.ui.navigation.SearchRoute
import com.campsite1191.cove.ui.navigation.SettingsRoute
import com.campsite1191.cove.view.PlaybackView
import com.campsite1191.cove.view.SplashView
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class BrowseActivity :
    LeanbackActivity(),
    SplashView {
    override var newIntent: Intent? = null

    @JvmField @Inject var splashPresenterBacking: SplashPresenter? = null
    private val splashPresenter: SplashPresenter get() = requireNotNull(splashPresenterBacking)

    private var navController: NavHostController? = null
    private var isNavigationReady = false
    private var isStartupIntentPending = true
    private val searchDoubleBack by lazy { DoubleBackManager(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (viewManager.topView == PlaybackView::class.java) {
            ModeSyncManager.instance.unregister(this)
        }

        newIntent = intent.takeIf { savedInstanceState == null }
        splashPresenter.view = this

        setContentView(
            ComposeView(this).apply {
                setContent {
                    CoveNavHost(
                        fragmentManager = supportFragmentManager,
                        onNavControllerCreated = { controller ->
                            navController = controller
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
        newIntent = intent
        isStartupIntentPending = true
        runPendingStartupIntent()
    }

    override fun onResume() {
        super.onResume()
        runPendingStartupIntent()
    }

    override fun onDestroy() {
        super.onDestroy()
        splashPresenter.onViewDestroyed()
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
        splashPresenter.onViewInitialized()
    }

    override fun initTheme() {
        setTheme(R.style.Theme_Modern)
        ColorScheme.apply(this)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Results shelves live in an AndroidView with its own Compose focus tree: their screen edges are handled here.
        if (event.action == KeyEvent.ACTION_DOWN &&
            navController?.currentDestination?.hasRoute(SearchRoute::class) == true
        ) {
            val fragment = supportFragmentManager.findFragmentByTag(SEARCH_FRAGMENT_TAG)

            if (fragment is SearchFragment && fragment.onKeyDown(event.keyCode)) {
                return true
            }
        }

        // As the channel activity: up from the first shelf goes to the header actions.
        if (event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_DPAD_UP &&
            navController?.currentDestination?.hasRoute(ChannelRoute::class) == true
        ) {
            val fragment = supportFragmentManager.findFragmentByTag(CHANNEL_FRAGMENT_TAG)

            if (fragment is ChannelFragment && fragment.onUpKey()) {
                return true
            }
        }

        // As the uploads activity: up from the first row goes to the search box.
        if (event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_DPAD_UP &&
            navController?.currentDestination?.hasRoute(ChannelUploadsRoute::class) == true
        ) {
            val fragment = supportFragmentManager.findFragmentByTag(CHANNEL_UPLOADS_FRAGMENT_TAG)

            if (fragment is ChannelUploadsFragment && fragment.onUpKey()) {
                return true
            }
        }

        return super.dispatchKeyEvent(event)
    }

    override fun onBackPressed() {
        val current = navController?.currentDestination

        if (current == null || current.hasRoute(BrowseRoute::class)) {
            val fragment = supportFragmentManager.findFragmentByTag(BROWSE_FRAGMENT_TAG)

            if (fragment is BrowseFragment && fragment.onBackPressed()) {
                return
            }
        } else if (current.hasRoute(SearchRoute::class)) {
            val fragment = supportFragmentManager.findFragmentByTag(SEARCH_FRAGMENT_TAG)

            if (fragment is SearchFragment && fragment.onBackPressed()) {
                return
            }

            // As the search activity: the search exit shortcut, then the NavHost goes back to Browse.
            if (generalData.searchExitShortcut == GeneralData.EXIT_DOUBLE_BACK) {
                searchDoubleBack.enableDoubleBackExit({ navController?.popBackStack() })
            } else {
                navController?.popBackStack()
            }
            return
        } else if (current.hasRoute(ChannelRoute::class)) {
            // As the channel activity: back goes to Browse. The destination's fragment finishes with it.
            navController?.popBackStack()
            return
        } else if (current.hasRoute(ChannelUploadsRoute::class)) {
            // As the uploads activity: the results of a search close first, then back goes up one level,
            // to the channel or Browse.
            val fragment = supportFragmentManager.findFragmentByTag(CHANNEL_UPLOADS_FRAGMENT_TAG)

            if (fragment is ChannelUploadsFragment && fragment.onBackPressed()) {
                return
            }

            navController?.popBackStack()
            return
        } else if (current.hasRoute(KeywordWordsRoute::class)) {
            // The words first return to the letter tabs; the next Back closes the screen.
            val fragment = supportFragmentManager.findFragmentByTag(KEYWORD_WORDS_FRAGMENT_TAG)

            if (fragment is KeywordWordsFragment && fragment.focusLetters()) {
                return
            }

            navController?.popBackStack()
            return
        } else if (current.hasRoute(SettingsRoute::class)) {
            // The sections opened one in another close first, as in SettingsCardsActivity;
            // else the NavHost goes back to Browse.
            val fragment = supportFragmentManager.findFragmentByTag(SETTINGS_FRAGMENT_TAG)

            if (fragment is SettingsCardsFragment && fragment.goBack()) {
                return
            }
        }

        super.onBackPressed()
    }
}
