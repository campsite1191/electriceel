package com.campsite1191.cove.ui.modern.signin

import android.content.Intent
import android.os.Bundle
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.common.LeanbackActivity
import com.campsite1191.cove.ui.modern.common.ColorScheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SignInActivity : LeanbackActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(android.R.id.content, SignInFragment())
                .commitNow()
        }
    }

    override fun initTheme() {
        setTheme(R.style.Theme_Modern)
        ColorScheme.apply(this)
    }

    override fun isRecreatedOnThemeOrLocaleChange(): Boolean = false

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)

        val fragment = supportFragmentManager.findFragmentById(android.R.id.content)

        if (fragment is SignInFragment) {
            fragment.onRestarted()
        }
    }

    override fun finish() {
        finishReally()
    }
}
