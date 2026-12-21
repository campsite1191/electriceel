package com.campsite1191.cove.smartyoutubetv2.common.app.models.data

import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter

class SettingsItem @JvmOverloads constructor(
    @JvmField val title: String,
    @JvmField val onClick: Runnable,
    @JvmField var imageResId: Int = -1
) {
    private var mDescription: String? = null
    private var mPanel: SettingsPanel? = null
    private var mCards: SettingsCardsPresenter.Cards? = null
    private var mIsRebuildable = false

    /**
     * What the card is about, shown while it has the focus: for the cards whose title doesn't say it (e.g. DeArrow)
     */
    fun setDescription(description: String?): SettingsItem {
        mDescription = description
        return this
    }

    /**
     * @return null when the card has none
     */
    val description: String?
        get() = mDescription

    /**
     * The rows of the settings panel the card opens, as it shows them: for the settings search (see SettingsCatalog)
     */
    fun setPanel(panel: SettingsPanel?): SettingsItem {
        mPanel = panel
        return this
    }

    /**
     * @return null when the card opens no settings panel (e.g. a section, or a panel loaded in the background)
     */
    fun getPanel(): SettingsPanel? = mPanel

    /**
     * The cards of the section the card opens: for the settings search (see SettingsCatalog)
     */
    fun setCards(cards: SettingsCardsPresenter.Cards?): SettingsItem {
        mCards = cards
        return this
    }

    /**
     * @return null when the card opens no section
     */
    fun getCards(): SettingsCardsPresenter.Cards? = mCards

    /**
     * The card's action only builds its dialog (no loading, no listener, no check started): it can be run again while the dialog
     * is shown, unseen, to show the settings changed under it, e.g. by the storage sync (see AppDialogPresenter.onSettingsSynced)
     */
    fun setRebuildable(): SettingsItem {
        mIsRebuildable = true
        return this
    }

    fun isRebuildable(): Boolean = mIsRebuildable
}
