package com.campsite1191.cove.ui.modern.browse

import android.os.Bundle
import androidx.compose.ui.platform.ComposeView
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import com.campsite1191.cove.R
import dagger.hilt.android.AndroidEntryPoint
import com.campsite1191.cove.ui.common.LeanbackActivity
import com.campsite1191.cove.ui.modern.common.ColorScheme
import com.campsite1191.cove.ui.modern.settings.SettingsCardsFragment
import com.campsite1191.cove.ui.navigation.BROWSE_FRAGMENT_TAG
import com.campsite1191.cove.ui.navigation.BrowseRoute
import com.campsite1191.cove.ui.navigation.CoveNavHost
import com.campsite1191.cove.ui.navigation.SETTINGS_FRAGMENT_TAG
import com.campsite1191.cove.ui.navigation.SettingsRoute

@AndroidEntryPoint
class BrowseActivity : LeanbackActivity() {
    private var navController: NavHostController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(ComposeView(this).apply {
            setContent {
                CoveNavHost(
                    fragmentManager = supportFragmentManager,
                    onNavControllerCreated = { navController = it },
                )
            }
        })
    }

    override fun initTheme() {
        setTheme(R.style.Theme_Modern)
        ColorScheme.apply(this)
    }

    override fun onBackPressed() {
        val current = navController?.currentDestination

        if (current == null || current.hasRoute(BrowseRoute::class)) {
            val fragment = supportFragmentManager.findFragmentByTag(BROWSE_FRAGMENT_TAG)

            if (fragment is BrowseFragment && fragment.onBackPressed()) {
                return
            }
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
