package com.campsite1191.cove.ui.modern.settings

import android.os.Bundle
import android.widget.FrameLayout
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.common.LeanbackActivity
import com.campsite1191.cove.ui.modern.common.ModernColorScheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * A settings section on its own screen in the modern skin (see the classic SettingsCardsActivity).
 */
@AndroidEntryPoint
class ModernSettingsCardsActivity : LeanbackActivity() {
    private var fragment: ModernSettingsCardsFragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val content = FrameLayout(this).apply { id = R.id.settings_cards_content }
        setContentView(content)

        if (savedInstanceState == null) {
            fragment = ModernSettingsCardsFragment()
            supportFragmentManager.beginTransaction()
                .replace(R.id.settings_cards_content, fragment!!)
                .commitNow()
        } else {
            fragment = supportFragmentManager.findFragmentById(R.id.settings_cards_content) as? ModernSettingsCardsFragment
        }
    }

    override fun initTheme() {
        setTheme(R.style.Theme_Modern)
        ModernColorScheme.apply(this)
    }

    override fun onReplaced() {
        fragment?.saveSelectedPosition()
    }

    override fun isRestartedInPlace(): Boolean = true

    override fun onBackPressed() {
        if (fragment?.goBack() == true) {
            return
        }

        super.onBackPressed()
    }
}
