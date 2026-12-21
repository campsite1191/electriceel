package com.campsite1191.cove.ui.modern.search

import android.os.Bundle
import android.widget.FrameLayout
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.common.LeanbackActivity
import com.campsite1191.cove.ui.modern.common.ModernColorScheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ModernSearchActivity : LeanbackActivity() {
    private var fragment: ModernSearchFragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = FrameLayout(this).apply { id = R.id.browse_container }
        setContentView(container)

        fragment = supportFragmentManager.findFragmentByTag(FRAGMENT_TAG) as? ModernSearchFragment

        if (fragment == null) {
            fragment = ModernSearchFragment()
            supportFragmentManager.beginTransaction()
                .replace(R.id.browse_container, fragment!!, FRAGMENT_TAG)
                .commitNow()
        }
    }

    override fun initTheme() {
        setTheme(R.style.Theme_Modern)
        ModernColorScheme.apply(this)
    }

    override fun isSearchScreen(): Boolean = true

    override fun finishReally() {
        super.finishReally()
        fragment?.onFinish()
    }

    companion object {
        private const val FRAGMENT_TAG = "modern_search"
    }
}
