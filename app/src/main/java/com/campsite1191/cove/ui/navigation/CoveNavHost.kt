package com.campsite1191.cove.ui.navigation

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.commit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.campsite1191.cove.R
import com.campsite1191.cove.browse.ui.keywords.KeywordWordsDestination
import com.campsite1191.cove.browse.ui.keywords.KeywordWordsController
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.di.ChannelEntryPoint
import com.campsite1191.cove.di.ChannelUploadsEntryPoint
import com.campsite1191.cove.di.KeywordWordsPresenterEntryPoint
import com.campsite1191.cove.di.SearchEntryPoint
import com.campsite1191.cove.di.SettingsCardsEntryPoint
import com.campsite1191.cove.di.SignInPresenterEntryPoint
import com.campsite1191.cove.di.WebBrowserEntryPoint
import com.campsite1191.cove.ui.browse.BrowseFragment
import com.campsite1191.cove.ui.dialogs.AppDialogHost
import com.campsite1191.cove.ui.channel.ChannelFragment
import com.campsite1191.cove.ui.channel.ChannelUploadsFragment
import com.campsite1191.cove.ui.playback.PlaybackDestination
import com.campsite1191.cove.ui.playback.PlaybackHandle
import com.campsite1191.cove.ui.search.SearchDestination
import com.campsite1191.cove.ui.search.SearchHandle
import com.campsite1191.cove.ui.settings.SettingsDestination
import com.campsite1191.cove.ui.settings.SettingsHandle
import com.campsite1191.cove.ui.signin.SignInDestination
import com.campsite1191.cove.ui.signin.SignInDestinationHandle
import com.campsite1191.cove.ui.webbrowser.WebBrowserDestination

/** The tag of the browse fragment while its conversion is in progress. */
const val BROWSE_FRAGMENT_TAG = "browse"
const val CHANNEL_FRAGMENT_TAG = "channel"
const val CHANNEL_UPLOADS_FRAGMENT_TAG = "channel_uploads"
const val SETTINGS_FRAGMENT_TAG = "settings"
const val KEYWORD_WORDS_FRAGMENT_TAG = "keyword_words"
const val WEB_BROWSER_FRAGMENT_TAG = "web_browser"
const val SIGN_IN_FRAGMENT_TAG = "sign_in"
const val PLAYBACK_FRAGMENT_TAG = "playback"

@Composable
fun CoveNavHost(
    state: CoveNavigationState,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    onNavControllerCreated: (NavHostController) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val fragmentManager = (context as? FragmentActivity)?.supportFragmentManager

    LaunchedEffect(navController) { onNavControllerCreated(navController) }

    DisposableEffect(navController, lifecycleOwner) {
        val presenter = SettingsCardsEntryPoint.from(context)
        val handler: (String?) -> Boolean = { path ->
            when {
                !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) -> false
                navController.currentDestination?.hasRoute(BrowseRoute::class) == true -> {
                    navController.navigate(SettingsRoute(path))
                    true
                }
                navController.currentDestination?.hasRoute(SettingsRoute::class) == true -> true
                else -> false
            }
        }
        presenter.openHandler = handler
        onDispose { if (presenter.openHandler === handler) presenter.openHandler = null }
    }

    DisposableEffect(navController, lifecycleOwner) {
        val presenter = SearchEntryPoint.from(context)
        val handler: (String?, Boolean) -> Boolean = { _, _ ->
            when {
                !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) -> false
                navController.currentDestination?.hasRoute(BrowseRoute::class) == true -> {
                    navController.navigate(SearchRoute)
                    true
                }
                else -> false
            }
        }
        presenter.openHandler = handler
        onDispose { if (presenter.openHandler === handler) presenter.openHandler = null }
    }

    DisposableEffect(navController, lifecycleOwner) {
        val presenter = ChannelEntryPoint.from(context)
        val handler: (String?) -> Boolean = { channelId ->
            when {
                !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) -> false
                navController.currentDestination?.hasRoute(BrowseRoute::class) == true -> {
                    navController.navigate(ChannelRoute(channelId))
                    true
                }
                navController.currentDestination?.hasRoute(ChannelRoute::class) == true -> true
                else -> false
            }
        }
        presenter.openHandler = handler
        onDispose { if (presenter.openHandler === handler) presenter.openHandler = null }
    }

    DisposableEffect(navController, lifecycleOwner) {
        val presenter = ChannelUploadsEntryPoint.from(context)
        val handler: (String?, String?) -> Boolean = { channelId, playlistId ->
            when {
                !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) -> false
                navController.currentDestination?.hasRoute(BrowseRoute::class) == true ||
                    navController.currentDestination?.hasRoute(ChannelRoute::class) == true -> {
                    navController.navigate(ChannelUploadsRoute(channelId, playlistId))
                    true
                }
                navController.currentDestination?.hasRoute(ChannelUploadsRoute::class) == true -> true
                else -> false
            }
        }
        presenter.openHandler = handler
        onDispose { if (presenter.openHandler === handler) presenter.openHandler = null }
    }

    DisposableEffect(navController, lifecycleOwner) {
        val presenter = SignInPresenterEntryPoint.from(context)
        val handler: () -> Boolean = {
            when {
                !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) -> false
                navController.currentDestination?.hasRoute(SignInRoute::class) == true -> {
                    state.onNewIntentHandler?.invoke()
                    true
                }
                else -> {
                    navController.navigate(SignInRoute)
                    true
                }
            }
        }
        presenter.openHandler = handler
        onDispose { if (presenter.openHandler === handler) presenter.openHandler = null }
    }

    DisposableEffect(navController, lifecycleOwner) {
        val presenter = KeywordWordsPresenterEntryPoint.from(context)
        val handler: () -> Boolean = {
            if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                false
            } else if (navController.currentDestination?.hasRoute(KeywordWordsRoute::class) == true) {
                true
            } else {
                navController.navigate(KeywordWordsRoute)
                true
            }
        }
        presenter.openHandler = handler
        onDispose { if (presenter.openHandler === handler) presenter.openHandler = null }
    }

    DisposableEffect(navController, lifecycleOwner) {
        val presenter = WebBrowserEntryPoint.from(context)
        val handler: () -> Boolean = {
            if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                false
            } else if (navController.currentDestination?.hasRoute(WebBrowserRoute::class) == true) {
                true
            } else {
                navController.navigate(WebBrowserRoute)
                true
            }
        }
        presenter.openHandler = handler
        onDispose { if (presenter.openHandler === handler) presenter.openHandler = null }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    NavHost(
        navController = navController,
        startDestination = BrowseRoute,
        modifier = modifier
    ) {
        composable<BrowseRoute> {
            FragmentDestination(
                fragmentManager = fragmentManager,
                containerId = R.id.browse_container,
                tag = BROWSE_FRAGMENT_TAG
            ) { BrowseFragment() }
        }

        composable<SearchRoute> {
            var searchHandle by remember { mutableStateOf<SearchHandle?>(null) }
            val handle = remember {
                object : DestinationHandle {
                    override fun onKeyDown(keyCode: Int): Boolean = searchHandle?.onKeyDown(keyCode) == true
                    override fun onBackPressed(): Boolean = searchHandle?.onBackPressed() == true
                }
            }
            DisposableEffect(Unit) {
                state.setHandle(handle)
                onDispose {
                    state.clearHandle(handle)
                    searchHandle?.onFinish()
                }
            }
            SearchDestination(
                onFinish = { navController.popBackStack() },
                selectSection = { sectionId ->
                    navController.popBackStack()
                    Handler(Looper.getMainLooper()).postDelayed(
                        { BrowseEntryPoint.from(context).selectSection(sectionId) },
                        150
                    )
                },
                onHandleAvailable = { searchHandle = it }
            )
        }

        composable<ChannelRoute> { entry ->
            val route = entry.toRoute<ChannelRoute>()
            FragmentDestination(
                fragmentManager = fragmentManager,
                containerId = R.id.channel_container,
                tag = CHANNEL_FRAGMENT_TAG
            ) {
                ChannelEntryPoint.from(context).setChannelId(route.channelId)
                ChannelFragment()
            }
            val handle = remember {
                object : DestinationHandle {
                    override fun onKeyDown(keyCode: Int): Boolean =
                        (fragmentManager?.findFragmentByTag(CHANNEL_FRAGMENT_TAG) as? ChannelFragment)?.onUpKey() == true
                    override fun onBackPressed(): Boolean = false
                }
            }
            DisposableEffect(Unit) {
                state.setHandle(handle)
                onDispose { state.clearHandle(handle) }
            }
        }

        composable<ChannelUploadsRoute> { entry ->
            val route = entry.toRoute<ChannelUploadsRoute>()
            FragmentDestination(
                fragmentManager = fragmentManager,
                containerId = R.id.channel_uploads_container,
                tag = CHANNEL_UPLOADS_FRAGMENT_TAG
            ) {
                ChannelUploadsEntryPoint.from(context).setChannelIds(route.channelId, route.playlistId)
                ChannelUploadsFragment()
            }
            val handle = remember {
                object : DestinationHandle {
                    override fun onKeyDown(keyCode: Int): Boolean =
                        (fragmentManager?.findFragmentByTag(CHANNEL_UPLOADS_FRAGMENT_TAG) as? ChannelUploadsFragment)?.onUpKey() == true
                    override fun onBackPressed(): Boolean =
                        (fragmentManager?.findFragmentByTag(CHANNEL_UPLOADS_FRAGMENT_TAG) as? ChannelUploadsFragment)?.onBackPressed() == true
                }
            }
            DisposableEffect(Unit) {
                state.setHandle(handle)
                onDispose { state.clearHandle(handle) }
            }
        }

        composable<SettingsRoute> { entry ->
            val route = entry.toRoute<SettingsRoute>()
            var settingsHandle by remember { mutableStateOf<SettingsHandle?>(null) }
            val handle = remember {
                object : DestinationHandle {
                    override fun onBackPressed(): Boolean = settingsHandle?.onBackPressed() == true
                }
            }
            DisposableEffect(Unit) {
                state.setHandle(handle)
                onDispose { state.clearHandle(handle) }
            }
            SettingsDestination(
                path = route.path,
                onFinish = { navController.popBackStack() },
                onHandleAvailable = { settingsHandle = it }
            )
        }

        composable<SignInRoute> {
            val handle = remember { SignInDestinationHandle() }
            DisposableEffect(handle) {
                state.onNewIntentHandler = { handle.onRestarted() }
                onDispose { if (state.onNewIntentHandler != null) state.onNewIntentHandler = null }
            }
            SignInDestination(onClose = { navController.popBackStack() }, handle = handle)
        }

        composable<KeywordWordsRoute> {
            val controller = remember { KeywordWordsController() }
            val handle = remember {
                object : DestinationHandle {
                    override fun onBackPressed(): Boolean = controller.focusLetters()
                }
            }
            DisposableEffect(Unit) {
                state.setHandle(handle)
                onDispose { state.clearHandle(handle) }
            }
            KeywordWordsDestination(controller = controller)
        }

        composable<WebBrowserRoute> {
            WebBrowserDestination(onClose = { navController.popBackStack() })
        }

        composable<PlaybackRoute> {
            var playbackHandle by remember { mutableStateOf<PlaybackHandle?>(null) }
            val handle = remember {
                object : DestinationHandle {
                    override fun onKeyEvent(event: android.view.KeyEvent): Boolean = playbackHandle?.onKeyEvent(event) == true
                    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
                        playbackHandle?.onTouchEvent(event)
                        return false
                    }
                    override fun onGenericMotionEvent(event: android.view.MotionEvent): Boolean {
                        playbackHandle?.onGenericMotionEvent(event)
                        return false
                    }
                }
            }
            DisposableEffect(Unit) {
                state.setHandle(handle)
                onDispose { state.clearHandle(handle) }
            }
            PlaybackDestination(
                onFinish = { navController.popBackStack() },
                onHandleAvailable = { playbackHandle = it }
            )
        }
    }
    AppDialogHost(state = state)
    }
}

@Composable
private fun FragmentDestination(
    fragmentManager: FragmentManager?,
    containerId: Int,
    tag: String,
    createFragment: () -> Fragment
) {
    if (fragmentManager == null) return
    var transactionQueued by remember { mutableStateOf(false) }

    DisposableEffect(fragmentManager) {
        onDispose {
            val fragment = fragmentManager.findFragmentByTag(tag)
            if (fragment != null) fragmentManager.commit { remove(fragment) }
        }
    }

    AndroidView(
        factory = { context ->
            FragmentContainerView(context).apply { id = containerId }
        },
        update = { container ->
            if (!transactionQueued && fragmentManager.findFragmentByTag(tag) == null) {
                transactionQueued = true
                fragmentManager.commit { replace(container.id, createFragment(), tag) }
            }
        }
    )
}
