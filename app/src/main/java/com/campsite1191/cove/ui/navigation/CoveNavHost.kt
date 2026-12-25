package com.campsite1191.cove.ui.navigation

import android.os.Handler
import android.os.Looper
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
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
import com.campsite1191.cove.ui.browse.BrowseDestination
import com.campsite1191.cove.ui.browse.BrowseHandle
import com.campsite1191.cove.ui.dialogs.AppDialogHost
import com.campsite1191.cove.ui.channel.ChannelDestination
import com.campsite1191.cove.ui.channel.ChannelHandle
import com.campsite1191.cove.ui.channel.ChannelUploadsDestination
import com.campsite1191.cove.ui.channel.ChannelUploadsHandle
import com.campsite1191.cove.ui.playback.PlaybackDestination
import com.campsite1191.cove.ui.playback.PlaybackHandle
import com.campsite1191.cove.ui.search.SearchDestination
import com.campsite1191.cove.ui.search.SearchHandle
import com.campsite1191.cove.ui.settings.SettingsDestination
import com.campsite1191.cove.ui.settings.SettingsHandle
import com.campsite1191.cove.ui.signin.SignInDestination
import com.campsite1191.cove.ui.signin.SignInDestinationHandle
import com.campsite1191.cove.ui.webbrowser.WebBrowserDestination
import com.campsite1191.cove.view.BrowseView
import com.campsite1191.cove.view.ChannelUploadsView
import com.campsite1191.cove.view.ChannelView
import com.campsite1191.cove.view.KeywordWordsView
import com.campsite1191.cove.view.PlaybackView
import com.campsite1191.cove.view.SearchView
import com.campsite1191.cove.view.SettingsCardsView
import com.campsite1191.cove.view.SignInView
import com.campsite1191.cove.view.WebBrowserView

@Composable
fun CoveNavHost(
    state: CoveNavigationState,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    onNavControllerCreated: (NavHostController) -> Unit = {},
    onDestinationChanged: (Class<*>?) -> Unit = {},
    navViewModel: CoveNavViewModel = hiltViewModel()
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(navController) { onNavControllerCreated(navController) }

    DisposableEffect(navController) {
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            val viewClass = when {
                destination.hasRoute(BrowseRoute::class) -> BrowseView::class.java
                destination.hasRoute(SearchRoute::class) -> SearchView::class.java
                destination.hasRoute(ChannelRoute::class) -> ChannelView::class.java
                destination.hasRoute(ChannelUploadsRoute::class) -> ChannelUploadsView::class.java
                destination.hasRoute(SettingsRoute::class) -> SettingsCardsView::class.java
                destination.hasRoute(SignInRoute::class) -> SignInView::class.java
                destination.hasRoute(KeywordWordsRoute::class) -> KeywordWordsView::class.java
                destination.hasRoute(WebBrowserRoute::class) -> WebBrowserView::class.java
                destination.hasRoute(PlaybackRoute::class) -> PlaybackView::class.java
                else -> null
            }
            onDestinationChanged(viewClass)
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose {
            navController.removeOnDestinationChangedListener(listener)
            onDestinationChanged(null)
        }
    }

    DisposableEffect(navController, lifecycleOwner) {
        val presenter = navViewModel.settingsCardsPresenter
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
        val presenter = navViewModel.searchPresenter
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
        val presenter = navViewModel.channelPresenter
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
        val presenter = navViewModel.channelUploadsPresenter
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
        val presenter = navViewModel.signInPresenter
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
        val presenter = navViewModel.keywordWordsPresenter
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
        val presenter = navViewModel.webBrowserPresenter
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
        modifier = modifier,
        enterTransition = {
            fadeIn(tween(220)) + scaleIn(
                initialScale = 0.96f,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f)
            )
        },
        exitTransition = { fadeOut(tween(150)) + scaleOut(targetScale = 1.02f) },
        popEnterTransition = { fadeIn(tween(200)) + scaleIn(initialScale = 1.02f) },
        popExitTransition = { fadeOut(tween(150)) + scaleOut(targetScale = 0.96f) }
    ) {
        composable<BrowseRoute> {
            var browseHandle by remember { mutableStateOf<BrowseHandle?>(null) }
            val handle = remember {
                object : DestinationHandle {
                    override fun onKeyDown(keyCode: Int): Boolean = browseHandle?.onKeyDown(keyCode) == true
                    override fun onBackPressed(): Boolean = browseHandle?.onBackPressed() == true
                }
            }
            DisposableEffect(Unit) {
                state.updateHandle(handle)
                onDispose { state.clearHandle(handle) }
            }
            BrowseDestination(onHandleAvailable = { browseHandle = it })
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
                state.updateHandle(handle)
                onDispose {
                    state.clearHandle(handle)
                    searchHandle?.onFinish()
                }
            }
            SearchDestination(
                onFinish = { navController.popBackStack() },
                selectSection = { sectionId ->
                    navController.popBackStack()
                    Handler.createAsync(Looper.getMainLooper()).postDelayed(
                        { navViewModel.browsePresenter.selectSection(sectionId) },
                        150
                    )
                },
                onHandleAvailable = { searchHandle = it }
            )
        }

        composable<ChannelRoute> { entry ->
            val route = entry.toRoute<ChannelRoute>()
            var channelHandle by remember { mutableStateOf<ChannelHandle?>(null) }
            val handle = remember {
                object : DestinationHandle {
                    override fun onKeyDown(keyCode: Int): Boolean = channelHandle?.onKeyDown(keyCode) == true
                }
            }
            DisposableEffect(Unit) {
                state.updateHandle(handle)
                onDispose { state.clearHandle(handle) }
            }
            ChannelDestination(
                channelId = route.channelId,
                onFinish = { navController.popBackStack() },
                onHandleAvailable = { channelHandle = it }
            )
        }

        composable<ChannelUploadsRoute> { entry ->
            val route = entry.toRoute<ChannelUploadsRoute>()
            var uploadsHandle by remember { mutableStateOf<ChannelUploadsHandle?>(null) }
            val handle = remember {
                object : DestinationHandle {
                    override fun onKeyDown(keyCode: Int): Boolean = uploadsHandle?.onKeyDown(keyCode) == true
                    override fun onBackPressed(): Boolean = uploadsHandle?.onBackPressed() == true
                }
            }
            DisposableEffect(Unit) {
                state.updateHandle(handle)
                onDispose { state.clearHandle(handle) }
            }
            ChannelUploadsDestination(
                channelId = route.channelId,
                playlistId = route.playlistId,
                onFinish = { navController.popBackStack() },
                onHandleAvailable = { uploadsHandle = it }
            )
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
                state.updateHandle(handle)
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
                state.updateHandle(handle)
                onDispose { state.clearHandle(handle) }
            }
            KeywordWordsDestination(controller = controller)
        }

        composable<WebBrowserRoute> {
            WebBrowserDestination(onClose = { navController.popBackStack() })
        }

        composable<PlaybackRoute>(
            enterTransition = { fadeIn(tween(180)) },
            exitTransition = { fadeOut(tween(140)) },
            popEnterTransition = { fadeIn(tween(180)) },
            popExitTransition = { fadeOut(tween(140)) }
        ) {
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
                state.updateHandle(handle)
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
