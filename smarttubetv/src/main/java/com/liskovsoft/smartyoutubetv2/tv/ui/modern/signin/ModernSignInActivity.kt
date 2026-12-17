package com.liskovsoft.smartyoutubetv2.tv.ui.modern.signin

import android.content.Intent
import android.os.Bundle
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme

class ModernSignInActivity : LeanbackActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(android.R.id.content, ModernSignInFragment())
                .commitNow()
        }
    }

    override fun initTheme() {
        setTheme(R.style.Theme_Modern)
        ModernColorScheme.apply(this)
    }

    override fun isRecreatedOnThemeOrLocaleChange(): Boolean = false

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)

        val fragment = supportFragmentManager.findFragmentById(android.R.id.content)

        if (fragment is ModernSignInFragment) {
            fragment.onRestarted()
        }
    }

    override fun finish() {
        finishReally()
    }
}
