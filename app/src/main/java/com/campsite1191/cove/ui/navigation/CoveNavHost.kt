package com.campsite1191.cove.ui.navigation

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
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute
import com.campsite1191.cove.R
import com.campsite1191.cove.di.SearchEntryPoint
import com.campsite1191.cove.di.SettingsCardsEntryPoint
import com.campsite1191.cove.ui.modern.browse.BrowseFragment
import com.campsite1191.cove.ui.modern.search.SearchFragment
import com.campsite1191.cove.ui.modern.settings.SettingsCardsFragment

/** The tag of the browse fragment, shared with [com.campsite1191.cove.ui.modern.browse.BrowseActivity]'s back handling. */
const val BROWSE_FRAGMENT_TAG = "modern_browse"

/** The tag of the search fragment, shared with [com.campsite1191.cove.ui.modern.browse.BrowseActivity]'s back handling. */
const val SEARCH_FRAGMENT_TAG = "modern_search"

/** The tag of the settings fragment, shared with [com.campsite1191.cove.ui.modern.browse.BrowseActivity]'s back handling. */
const val SETTINGS_FRAGMENT_TAG = "modern_settings"

/**
 * The app's navigation graph: a single activity hosts this [NavHost], and each destination is a
 * type-safe route (see [BrowseRoute], [SearchRoute], [SettingsRoute]).
 */
@Composable
fun CoveNavHost(
    fragmentManager: FragmentManager,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    onNavControllerCreated: (NavHostController) -> Unit = {},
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

    NavHost(
        navController = navController,
        startDestination = BrowseRoute,
        modifier = modifier,
    ) {
        composable<BrowseRoute> {
            FragmentContainer(
                fragmentManager = fragmentManager,
                containerId = R.id.browse_container,
                tag = BROWSE_FRAGMENT_TAG,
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
                tag = SEARCH_FRAGMENT_TAG,
            ) {
                SearchFragment().apply {
                    finishAction = { navController.popBackStack() }
                }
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
                tag = SETTINGS_FRAGMENT_TAG,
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
    createFragment: () -> Fragment,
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
        },
    )
}
