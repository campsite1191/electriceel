package com.campsite1191.cove.browse.ui.keywords

import android.os.Bundle
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.common.LeanbackActivity
import com.campsite1191.cove.ui.modern.common.ModernColorScheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class KeywordWordsActivity : LeanbackActivity() {
    private var fragment: KeywordWordsFragment? = null

    /**
     * A classic layout shown in the modern app: its colors, this screen's own look.
     */
    override fun initTheme() {
        super.initTheme()
        ModernColorScheme.applyToClassicScreen(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.fragment_keyword_words)
        fragment = supportFragmentManager.findFragmentById(R.id.keyword_words_fragment) as KeywordWordsFragment?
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
}
