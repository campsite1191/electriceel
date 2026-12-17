package com.liskovsoft.smartyoutubetv2.tv.ui.modern.search

import android.os.Bundle
import android.widget.FrameLayout
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme

class ModernSearchActivity : LeanbackActivity() {
    private var fragment: ModernSearchFragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = FrameLayout(this).apply { id = R.id.modern_browse_container }
        setContentView(container)

        fragment = supportFragmentManager.findFragmentByTag(FRAGMENT_TAG) as? ModernSearchFragment

        if (fragment == null) {
            fragment = ModernSearchFragment()
            supportFragmentManager.beginTransaction()
                .replace(R.id.modern_browse_container, fragment!!, FRAGMENT_TAG)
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
