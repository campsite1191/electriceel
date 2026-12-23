package com.campsite1191.cove.browse.ui.keywords

import android.os.Bundle
import android.widget.FrameLayout
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.common.LeanbackActivity
import com.campsite1191.cove.ui.modern.common.ColorScheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class KeywordWordsActivity : LeanbackActivity() {
    private var fragment: KeywordWordsFragment? = null

    override fun initTheme() {
        setTheme(R.style.Theme_Modern)
        ColorScheme.apply(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = FrameLayout(this).apply { id = R.id.browse_container }
        setContentView(container)

        fragment = supportFragmentManager.findFragmentByTag(FRAGMENT_TAG) as? KeywordWordsFragment

        if (fragment == null) {
            val created = KeywordWordsFragment()
            fragment = created
            supportFragmentManager.beginTransaction()
                .replace(R.id.browse_container, created, FRAGMENT_TAG)
                .commitNow()
        }
    }

    override fun onBackPressed() {
        // The words first go back to the tabs, the tabs close the screen
        if (fragment?.focusLetters() == true) {
            return
        }

        super.onBackPressed()
    }

    override fun finishReally() {
        super.finishReally()

        fragment?.onFinish()
    }

    private companion object {
        private const val FRAGMENT_TAG = "keyword_words"
    }
}
