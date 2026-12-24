package com.campsite1191.cove.model

import com.campsite1191.cove.presenter.SettingsCardsPresenter

class SettingsItem constructor(
    val title: String,
    val onClick: Runnable,
    var imageResId: Int = -1
) {
    /**
     * What the card is about, shown while it has the focus: for the cards whose title doesn't say it (e.g. DeArrow)
     */
    var description: String? = null
        private set

    /**
     * The rows of the settings panel the card opens, as it shows them: for the settings search (see SettingsCatalog)
     */
    var panel: SettingsPanel? = null
        private set

    /**
     * The cards of the section the card opens: for the settings search (see SettingsCatalog)
     */
    var cards: SettingsCardsPresenter.Cards? = null
        private set

    /**
     * The card's action only builds its dialog (no loading, no listener, no check started): it can be run again while the dialog
     * is shown, unseen, to show the settings changed under it, e.g. by the storage sync (see AppDialogPresenter.onSettingsSynced)
     */
    var isRebuildable = false
        private set

    fun withDescription(description: String?): SettingsItem {
        this.description = description
        return this
    }

    fun withPanel(panel: SettingsPanel?): SettingsItem {
        this.panel = panel
        return this
    }

    fun withCards(cards: SettingsCardsPresenter.Cards?): SettingsItem {
        this.cards = cards
        return this
    }

    fun markRebuildable(): SettingsItem {
        isRebuildable = true
        return this
    }
}
