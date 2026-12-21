package com.campsite1191.cove.ui.modern.browse

import android.os.Bundle
import android.widget.FrameLayout
import com.campsite1191.cove.R
import dagger.hilt.android.AndroidEntryPoint
import com.campsite1191.cove.ui.common.LeanbackActivity
import com.campsite1191.cove.ui.modern.common.ModernColorScheme

@AndroidEntryPoint
class ModernBrowseActivity : LeanbackActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = FrameLayout(this).apply { id = R.id.modern_browse_container }
        setContentView(container)

        if (supportFragmentManager.findFragmentByTag(FRAGMENT_TAG) == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.modern_browse_container, ModernBrowseFragment(), FRAGMENT_TAG)
                .commitNow()
        }
    }

    override fun initTheme() {
        setTheme(R.style.Theme_Modern)
        ModernColorScheme.apply(this)
    }

    override fun onBackPressed() {
        val fragment = supportFragmentManager.findFragmentByTag(FRAGMENT_TAG)

        if (fragment is ModernBrowseFragment && fragment.onBackPressed()) {
            return
        }

        super.onBackPressed()
    }

    companion object {
        private const val FRAGMENT_TAG = "modern_browse"
    }
}
