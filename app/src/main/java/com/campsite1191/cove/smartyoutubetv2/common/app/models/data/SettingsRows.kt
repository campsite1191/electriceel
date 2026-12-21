package com.campsite1191.cove.smartyoutubetv2.common.app.models.data

import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionCategory
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem

/**
 * Where the rows of a settings panel are put: the dialog that shows them (AppDialogPresenter), or a list that only keeps them
 * (see SettingsPanel.collect), e.g. for the settings search.
 */
fun interface SettingsRows {
    fun appendCategory(category: OptionCategory)

    /**
     * The row that has the focus as the panel opens: of the dialog only
     */
    fun setFocusedItem(item: OptionItem?) {
    }

    fun appendRadioCategory(categoryTitle: CharSequence?, items: List<OptionItem>?) {
        appendCategory(OptionCategory.radioList(categoryTitle, items))
    }

    fun appendCheckedCategory(categoryTitle: CharSequence?, items: List<OptionItem>?) {
        appendCategory(OptionCategory.checkedList(categoryTitle, items))
    }

    /**
     * Its items are each a switch, see {@link OptionCategory#toggleList}
     */
    fun appendToggleCategory(categoryTitle: CharSequence?, items: List<OptionItem>?) {
        appendCategory(OptionCategory.toggleList(categoryTitle, items))
    }

    /**
     * Its items are moved up and down, see {@link OptionCategory#reorderList}
     */
    fun appendReorderCategory(categoryTitle: CharSequence?, items: List<OptionItem>?, onReorder: OptionCategory.OnReorder) {
        appendCategory(OptionCategory.reorderList(categoryTitle, items, onReorder))
    }

    fun appendStringsCategory(categoryTitle: CharSequence?, items: List<OptionItem>?) {
        appendCategory(OptionCategory.stringList(categoryTitle, items))
    }

    fun appendLongTextCategory(categoryTitle: CharSequence?, item: OptionItem) {
        appendCategory(OptionCategory.longText(categoryTitle, item))
    }

    /**
     * @param isLinkified its addresses and time codes are links
     */
    fun appendLongTextCategory(categoryTitle: CharSequence?, item: OptionItem, isLinkified: Boolean) {
        appendCategory(OptionCategory.longText(categoryTitle, item, isLinkified))
    }

    fun appendChatCategory(categoryTitle: CharSequence?, item: OptionItem) {
        appendCategory(OptionCategory.chat(categoryTitle, item))
    }

    /**
     * @param subtitle on its own line under the title (e.g. the number of comments), null for none
     */
    fun appendCommentsCategory(categoryTitle: CharSequence?, subtitle: CharSequence?, item: OptionItem) {
        appendCategory(OptionCategory.comments(categoryTitle, subtitle, item))
    }

    fun appendSingleSwitch(optionItem: OptionItem) {
        appendCategory(OptionCategory.singleSwitch(optionItem))
    }

    fun appendSingleButton(optionItem: OptionItem) {
        appendCategory(OptionCategory.singleButton(optionItem))
    }
}
