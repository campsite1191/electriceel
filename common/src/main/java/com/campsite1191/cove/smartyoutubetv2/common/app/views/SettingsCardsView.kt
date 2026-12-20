package com.campsite1191.cove.smartyoutubetv2.common.app.views

import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsItem

/**
 * A settings section on its own screen, one list of cards (see SettingsCardsPresenter)
 */
interface SettingsCardsView {
    /**
     * @param title of the screen, e.g. "Player - Options"
     * @param cardsTitle of the section, the start of its panel titles (e.g. "Options - Seek options")
     * @param selectedPosition the card to focus
     */
    fun update(title: String, cardsTitle: String, items: List<SettingsItem>, selectedPosition: Int)
    val selectedPosition: Int
    fun finish()
}
