package com.liskovsoft.smartyoutubetv2.tv.ui.keywords

import android.os.Bundle
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme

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
