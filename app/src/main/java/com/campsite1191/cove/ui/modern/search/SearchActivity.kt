package com.campsite1191.cove.ui.modern.search

import android.os.Bundle
import android.view.KeyEvent
import android.widget.FrameLayout
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.common.LeanbackActivity
import com.campsite1191.cove.ui.modern.common.ColorScheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SearchActivity : LeanbackActivity() {
    private var fragment: SearchFragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = FrameLayout(this).apply { id = R.id.browse_container }
        setContentView(container)

        fragment = supportFragmentManager.findFragmentByTag(FRAGMENT_TAG) as? SearchFragment

        if (fragment == null) {
            fragment = SearchFragment()
            supportFragmentManager.beginTransaction()
                .replace(R.id.browse_container, requireNotNull(fragment), FRAGMENT_TAG)
                .commitNow()
        }
    }

    override fun initTheme() {
        setTheme(R.style.Theme_Modern)
        ColorScheme.apply(this)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && fragment?.onKeyDown(event.keyCode) == true) {
            return true
        }

        return super.dispatchKeyEvent(event)
    }

    override fun isSearchScreen(): Boolean = true

    override fun onBackPressed() {
        if (fragment?.onBackPressed() == true) {
            return
        }

        super.onBackPressed()
    }

    override fun finishReally() {
        super.finishReally()
        fragment?.onFinish()
    }

    companion object {
        private const val FRAGMENT_TAG = "modern_search"
    }
}
