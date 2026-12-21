package com.campsite1191.cove.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.commit
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.modern.browse.ModernBrowseFragment

/** The tag of the browse fragment, shared with [com.campsite1191.cove.ui.modern.browse.ModernBrowseActivity]'s back handling. */
const val BROWSE_FRAGMENT_TAG = "modern_browse"

/**
 * The app's navigation graph: a single activity hosts this [NavHost], and each destination is a
 * type-safe route (see [BrowseRoute], [SettingsRoute]).
 */
@Composable
fun CoveNavHost(
    fragmentManager: FragmentManager,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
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
            ) { ModernBrowseFragment() }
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
