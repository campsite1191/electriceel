package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui

import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel

interface OptionItem {
    fun getId(): Int
    fun getTitle(): CharSequence?
    fun getDescription(): CharSequence?

    /**
     * A single button's, while it's shown (e.g. a check's results, as they come): its row shows the new one at once. On the main
     * thread. A description of several lines shows each of them (two at most otherwise).
     */
    fun setDescription(description: CharSequence?)

    /**
     * Set by the row that shows the item: called with each new description (see setDescription)
     */
    fun setOnDescriptionChange(onChange: Runnable?)

    /**
     * A single button's work (e.g. Check for updates): its row shows a spinner at its end while the work runs. The spinner's place
     * is kept while it doesn't, so nothing in the row moves when it shows. Null: none.
     */
    fun setBusyState(state: BusyState?)
    fun getBusyState(): BusyState?
    fun isSelected(): Boolean
    fun onSelect(isSelected: Boolean)

    /**
     * The state shown, without calling the callback: e.g. the state of a newer build of the same dialog, for a setting changed
     * elsewhere (see AppDialogPresenter.onSettingsSynced)
     */
    fun setSelected(isSelected: Boolean)
    fun getData(): Any?
    fun setRequired(vararg items: OptionItem)
    fun getRequired(): Array<OptionItem>?
    fun setRadio(vararg items: OptionItem)
    fun getRadio(): Array<OptionItem>?

    /**
     * Grey out this item (and ignore clicks) while the other item of the same checked list is selected
     */
    fun setDisabledBy(item: OptionItem?)
    fun getDisabledBy(): OptionItem?

    /**
     * Grey out this item of a checked list (and ignore clicks) for as long as the list is shown
     */
    fun setEnabled(isEnabled: Boolean)
    fun isEnabled(): Boolean

    /**
     * Show this item of a checked list as a line of text: no checkbox, can't be focused or selected.<br/>
     * A single button: its title and description, as a row's, but it can't be focused or pressed.
     */
    fun setNote(isNote: Boolean)
    fun isNote(): Boolean

    /**
     * A single switch's description in exactly this many lines, cut with "…" past them: its row keeps its height whatever the
     * text, so the rows below never move when it changes (e.g. a status). 0: as many as the layout takes.
     */
    fun setSummaryLines(lines: Int)
    fun getSummaryLines(): Int

    /**
     * Show this item of a checked list as a line between the items above and below it: no title or checkbox, can't be focused or selected
     */
    fun setSeparator(isSeparator: Boolean)
    fun isSeparator(): Boolean

    /**
     * Show this item of a checked list as the title of the items below it: no checkbox, can't be focused or selected
     */
    fun setLabel(isLabel: Boolean)
    fun isLabel(): Boolean

    /**
     * Show this item of a checked list as a row that opens a menu: no checkbox, selecting it calls the callback and leaves it unchecked
     */
    fun setMenu(isMenu: Boolean)
    fun isMenu(): Boolean

    /**
     * Of a row that opens a menu: the rows of that menu, as it shows them (see SettingsPanel). Found by the settings search.
     */
    fun setPanel(panel: SettingsPanel?)

    /**
     * @return null when none is set
     */
    fun getPanel(): SettingsPanel?

    /**
     * Show this item of a checked list as a switch instead of a checkbox
     */
    fun setToggle(isToggle: Boolean)
    fun isToggle(): Boolean

    /**
     * Check or uncheck the other items of the same checked list along with this one (e.g. "All"). It's checked while they all are.
     */
    fun setSelectAll(vararg items: OptionItem)
    fun getSelectAll(): Array<OptionItem>?

    /**
     * A single button's image, shown round at the start of its row (e.g. a channel's avatar). Null: none.
     */
    fun setIconUrl(iconUrl: String?)
    fun getIconUrl(): String?

    /**
     * Of a radio list of color schemes: the scheme's id (MainUIData.ColorScheme), its colors shown as a tile on the modern
     * settings page. -1: none.
     */
    fun setSwatchId(swatchId: Int)
    fun getSwatchId(): Int
    fun getChatReceiver(): ChatReceiver?
    fun getCommentsReceiver(): CommentsReceiver?
}
