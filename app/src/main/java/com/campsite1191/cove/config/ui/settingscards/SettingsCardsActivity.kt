package com.campsite1191.cove.config.ui.settingscards

import android.os.Bundle
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.common.LeanbackActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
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
