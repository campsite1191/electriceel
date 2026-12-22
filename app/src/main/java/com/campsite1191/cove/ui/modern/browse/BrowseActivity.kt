package com.campsite1191.cove.ui.modern.browse

import android.os.Bundle
import androidx.compose.ui.platform.ComposeView
import com.campsite1191.cove.R
import dagger.hilt.android.AndroidEntryPoint
import com.campsite1191.cove.ui.common.LeanbackActivity
import com.campsite1191.cove.ui.modern.common.ColorScheme
import com.campsite1191.cove.ui.navigation.BROWSE_FRAGMENT_TAG
import com.campsite1191.cove.ui.navigation.CoveNavHost

@AndroidEntryPoint
class BrowseActivity : LeanbackActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(ComposeView(this).apply {
            setContent { CoveNavHost(fragmentManager = supportFragmentManager) }
        })
    }

    override fun initTheme() {
        setTheme(R.style.Theme_Modern)
        ColorScheme.apply(this)
    }

    override fun onBackPressed() {
        val fragment = supportFragmentManager.findFragmentByTag(BROWSE_FRAGMENT_TAG)

        if (fragment is BrowseFragment && fragment.onBackPressed()) {
            return
        }

        super.onBackPressed()
    }
}
