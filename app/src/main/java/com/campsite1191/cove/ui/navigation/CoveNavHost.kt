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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.Fragment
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
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.di.ChannelEntryPoint
import com.campsite1191.cove.di.ChannelUploadsEntryPoint
import com.campsite1191.cove.di.SearchEntryPoint
import com.campsite1191.cove.di.SettingsCardsEntryPoint
import com.campsite1191.cove.ui.modern.browse.BrowseFragment
import com.campsite1191.cove.ui.modern.channel.ChannelFragment
import com.campsite1191.cove.ui.modern.channel.ChannelUploadsFragment
import com.campsite1191.cove.ui.modern.search.SearchFragment
import com.campsite1191.cove.ui.modern.settings.SettingsCardsFragment

/** The tag of the browse fragment, shared with [com.campsite1191.cove.ui.modern.browse.BrowseActivity]'s back handling. */
const val BROWSE_FRAGMENT_TAG = "modern_browse"

/** The tag of the search fragment, shared with [com.campsite1191.cove.ui.modern.browse.BrowseActivity]'s back handling. */
const val SEARCH_FRAGMENT_TAG = "modern_search"

/** The tag of the channel fragment, shared with [com.campsite1191.cove.ui.modern.browse.BrowseActivity]'s key handling. */
const val CHANNEL_FRAGMENT_TAG = "modern_channel"

/** The tag of the channel uploads fragment, shared with [com.campsite1191.cove.ui.modern.browse.BrowseActivity]'s key handling. */
const val CHANNEL_UPLOADS_FRAGMENT_TAG = "modern_channel_uploads"

/** The tag of the settings fragment, shared with [com.campsite1191.cove.ui.modern.browse.BrowseActivity]'s back handling. */
const val SETTINGS_FRAGMENT_TAG = "modern_settings"

/**
 * The app's navigation graph: a single activity hosts this [NavHost], and each destination is a
 * type-safe route (see [BrowseRoute], [SearchRoute], [ChannelRoute], [ChannelUploadsRoute], [SettingsRoute]).
 */
@Composable
fun CoveNavHost(
    fragmentManager: FragmentManager,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    onNavControllerCreated: (NavHostController) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(navController) { onNavControllerCreated(navController) }

    // Settings opens on this graph while the browse screen is shown: the presenter keeps its
    // sections, the destination shows them. Elsewhere (e.g. under playback) it still starts its activity.
    DisposableEffect(navController, lifecycleOwner) {
        val presenter = SettingsCardsEntryPoint.from(context)
        val handler: (String?) -> Boolean = { path ->
            when {
                !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) -> false

                navController.currentDestination?.hasRoute(BrowseRoute::class) == true -> {
                    navController.navigate(SettingsRoute(path))
                    true
                }

                // Already there: the fragment shows the sections the presenter now has.
                navController.currentDestination?.hasRoute(SettingsRoute::class) == true -> true

                else -> false
            }
        }
        presenter.openHandler = handler
        onDispose { if (presenter.openHandler === handler) presenter.openHandler = null }
    }

    // Search opens on this graph while the browse screen is shown. Elsewhere (e.g. under playback) it
    // still starts its activity. The query and voice ask stay in the presenter until the fragment shows.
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

    // A channel opens on this graph from the browse screen, or while one is shown (it updates in place,
    // as its activity did). Elsewhere (e.g. under playback) it still starts its activity.
    DisposableEffect(navController, lifecycleOwner) {
        val presenter = ChannelEntryPoint.from(context)
        val handler: (String?) -> Boolean = { channelId ->
            when {
                !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) -> false

                navController.currentDestination?.hasRoute(BrowseRoute::class) == true -> {
                    navController.navigate(ChannelRoute(channelId))
                    true
                }

                // Already there: the fragment shows the channel the presenter now has.
                navController.currentDestination?.hasRoute(ChannelRoute::class) == true -> true

                else -> false
            }
        }
        presenter.openHandler = handler
        onDispose { if (presenter.openHandler === handler) presenter.openHandler = null }
    }

    // A channel's uploads or a playlist opens on this graph from the browse screen or a channel page, or while
    // one is shown (it updates in place, as its activity did). Elsewhere (e.g. under playback) it still starts
    // its activity.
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

                // Already there: the fragment shows the uploads the presenter now has.
                navController.currentDestination?.hasRoute(ChannelUploadsRoute::class) == true -> true

                else -> false
            }
        }
        presenter.openHandler = handler
        onDispose { if (presenter.openHandler === handler) presenter.openHandler = null }
    }

    NavHost(
        navController = navController,
        startDestination = BrowseRoute,
        modifier = modifier
    ) {
        composable<BrowseRoute> {
            // The fragment goes with the destination: returning from another route gets a fresh container and view.
            DisposableEffect(fragmentManager) {
                onDispose {
                    val fragment = fragmentManager.findFragmentByTag(BROWSE_FRAGMENT_TAG)
                    if (fragment != null) {
                        fragmentManager.commit { remove(fragment) }
                    }
                }
            }

            FragmentContainer(
                fragmentManager = fragmentManager,
                containerId = R.id.browse_container,
                tag = BROWSE_FRAGMENT_TAG
            ) { BrowseFragment() }
        }

        composable<SearchRoute> {
            // As the activity that ends: the fragment goes with the destination, so the presenter
            // isn't left with it when the screen is opened again.
            DisposableEffect(fragmentManager) {
                onDispose {
                    val fragment = fragmentManager.findFragmentByTag(SEARCH_FRAGMENT_TAG)
                    if (fragment != null) {
                        (fragment as? SearchFragment)?.onFinish()
                        fragmentManager.commit { remove(fragment) }
                    }
                }
            }

            FragmentContainer(
                fragmentManager = fragmentManager,
                containerId = R.id.search_container,
                tag = SEARCH_FRAGMENT_TAG
            ) {
                SearchFragment().apply {
                    finishAction = { navController.popBackStack() }
                    selectSectionAction = { sectionId ->
                        navController.popBackStack()
                        // Let Browse return to the foreground and its view attach before selecting there.
                        Handler(Looper.getMainLooper()).postDelayed(
                            { BrowseEntryPoint.from(context).selectSection(sectionId) },
                            150
                        )
                    }
                }
            }
        }

        composable<ChannelRoute> { entry ->
            val route = entry.toRoute<ChannelRoute>()

            // As the activity that ends: the fragment goes with the destination, so the presenter
            // isn't left with it when the screen is opened again.
            DisposableEffect(fragmentManager) {
                onDispose {
                    val fragment = fragmentManager.findFragmentByTag(CHANNEL_FRAGMENT_TAG)
                    if (fragment != null) {
                        (fragment as? ChannelFragment)?.onFinish()
                        fragmentManager.commit { remove(fragment) }
                    }
                }
            }

            FragmentContainer(
                fragmentManager = fragmentManager,
                containerId = R.id.channel_container,
                tag = CHANNEL_FRAGMENT_TAG
            ) {
                // The presenter shows the channel the route names, as its activity did.
                ChannelEntryPoint.from(context).setChannelId(route.channelId)
                ChannelFragment()
            }
        }

        composable<ChannelUploadsRoute> { entry ->
            val route = entry.toRoute<ChannelUploadsRoute>()

            // As the activity that ends: the fragment goes with the destination, so the presenter
            // isn't left with it when the screen is opened again.
            DisposableEffect(fragmentManager) {
                onDispose {
                    val fragment = fragmentManager.findFragmentByTag(CHANNEL_UPLOADS_FRAGMENT_TAG)
                    if (fragment != null) {
                        (fragment as? ChannelUploadsFragment)?.onFinish()
                        fragmentManager.commit { remove(fragment) }
                    }
                }
            }

            FragmentContainer(
                fragmentManager = fragmentManager,
                containerId = R.id.channel_uploads_container,
                tag = CHANNEL_UPLOADS_FRAGMENT_TAG
            ) {
                // The presenter shows the uploads the route names, as its activity did.
                ChannelUploadsEntryPoint.from(context).setChannelIds(route.channelId, route.playlistId)
                ChannelUploadsFragment()
            }
        }

        composable<SettingsRoute> { entry ->
            val route = entry.toRoute<SettingsRoute>()

            // As the activity that ends: the fragment goes with the destination, so the presenter
            // isn't left with it when the screen is opened again.
            DisposableEffect(fragmentManager) {
                onDispose {
                    val fragment = fragmentManager.findFragmentByTag(SETTINGS_FRAGMENT_TAG)
                    if (fragment != null) fragmentManager.commit { remove(fragment) }
                }
            }

            FragmentContainer(
                fragmentManager = fragmentManager,
                containerId = R.id.settings_container,
                tag = SETTINGS_FRAGMENT_TAG
            ) {
                SettingsCardsFragment.newInstance(route.path).apply {
                    finishAction = { navController.popBackStack() }
                }
            }
        }
    }
}

/**
 * Hosts a fragment inside a Compose destination: the FragmentManager owns the fragment (and
 * restores it), while this destination provides the container view it is shown in.
 */
@Composable
private fun FragmentContainer(
    fragmentManager: FragmentManager,
    containerId: Int,
    tag: String,
    createFragment: () -> Fragment
) {
    // A transaction is posted, so guard against queueing a second one before it runs.
    var transactionQueued by remember { mutableStateOf(false) }

    AndroidView(
        factory = { context ->
            FragmentContainerView(context).apply { id = containerId }
        },
        update = { container ->
            // After a recreation the FragmentManager restores the fragment: add it only once.
            if (!transactionQueued && fragmentManager.findFragmentByTag(tag) == null) {
                transactionQueued = true
                fragmentManager.commit {
                    replace(container.id, createFragment(), tag)
                }
            }
        }
    )
}
