package com.liskovsoft.smartyoutubetv2.tv.ui.settingscards

import android.os.Bundle
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity

class SettingsCardsActivity : LeanbackActivity() {
    private var fragment: SettingsCardsFragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings_cards)
        fragment = supportFragmentManager.findFragmentById(R.id.settings_cards_fragment) as SettingsCardsFragment?
    }

    override fun onReplaced() {
        // The screen of the other skin focuses the same card (see SettingsCardsPresenter.onViewSaved)
        fragment?.saveSelectedPosition()
    }

    override fun isRestartedInPlace(): Boolean {
        // The new instance focuses the same card (onReplaced)
        return true
    }

    override fun onBackPressed() {
        // A section opened from a card (e.g. Player - Options) goes back to its parent first
        if (fragment?.goBack() == true) {
            return
        }

        super.onBackPressed()
    }
}
