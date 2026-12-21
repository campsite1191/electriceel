package com.campsite1191.cove.ui.modern.signin

import android.content.Intent
import android.os.Bundle
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.common.LeanbackActivity
import com.campsite1191.cove.ui.modern.common.ModernColorScheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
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
