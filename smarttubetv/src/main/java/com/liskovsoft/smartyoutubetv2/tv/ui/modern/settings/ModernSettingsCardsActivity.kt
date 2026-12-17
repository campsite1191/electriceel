package com.liskovsoft.smartyoutubetv2.tv.ui.modern.settings

import android.os.Bundle
import android.widget.FrameLayout
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme

/**
 * A settings section on its own screen in the modern skin (see the classic SettingsCardsActivity).
 */
class ModernSettingsCardsActivity : LeanbackActivity() {
    private var fragment: ModernSettingsCardsFragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val content = FrameLayout(this).apply { id = R.id.modern_settings_cards_content }
        setContentView(content)

        if (savedInstanceState == null) {
            fragment = ModernSettingsCardsFragment()
            supportFragmentManager.beginTransaction()
                .replace(R.id.modern_settings_cards_content, fragment!!)
                .commitNow()
        } else {
            fragment = supportFragmentManager.findFragmentById(R.id.modern_settings_cards_content) as? ModernSettingsCardsFragment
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
