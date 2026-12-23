package com.campsite1191.cove.playback.models.ui

import java.util.Collections

class OptionCategory private constructor(
    val id: Int,
    val type: Int,
    val title: CharSequence?,
    val options: List<OptionItem>?,
    val qrCodeText: String?,
    val onReorder: OnReorder?,
    val isLinkified: Boolean,
    val subtitle: CharSequence?
) {
    /**
     * The items of a list that's put in order (see [reorderList])
     */
    fun interface OnReorder {
        /**
         * @param items all of them, in their new order
         */
        fun onReorder(items: List<OptionItem>?)
    }

    companion object {
        const val TYPE_RADIO_LIST = 0
        const val TYPE_CHECKBOX_LIST = 1
        const val TYPE_SINGLE_SWITCH = 2
        const val TYPE_SINGLE_BUTTON = 3
        const val TYPE_STRING_LIST = 4
        const val TYPE_LONG_TEXT = 5
        const val TYPE_CHAT = 6
        const val TYPE_COMMENTS = 7
        const val TYPE_REORDER_LIST = 9

                fun radioList(title: CharSequence?, items: List<OptionItem>?): OptionCategory =
            OptionCategory(-1, TYPE_RADIO_LIST, title, items, null, null, true, null)

                fun checkedList(title: CharSequence?, items: List<OptionItem>?): OptionCategory =
            OptionCategory(-1, TYPE_CHECKBOX_LIST, title, items, null, null, true, null)

        /**
         * A checked list whose items are each a switch (see [OptionItem.setToggle]): settings of their own, not choices of one
         * setting. Notes, separators, labels, menus and radio items keep their own rows.
         */
                fun toggleList(title: CharSequence?, items: List<OptionItem>?): OptionCategory = checkedList(title, markToggles(items))

        /**
         * See [toggleList]
         */
                fun toggleList(id: Int, title: CharSequence?, items: List<OptionItem>?): OptionCategory =
            from(id, TYPE_CHECKBOX_LIST, title, markToggles(items))

        private fun markToggles(items: List<OptionItem>?): List<OptionItem>? {
            if (items == null) {
                return null
            }

            for (item in items) {
                if (!item.isNote() && !item.isSeparator() && !item.isLabel() && !item.isMenu() && item.getRadio() == null) {
                    item.setToggle(true)
                }
            }

            return items
        }

                fun stringList(title: CharSequence?, items: List<OptionItem>?): OptionCategory =
            OptionCategory(-1, TYPE_STRING_LIST, title, items, null, null, true, null)

        /**
         * Its items are moved up and down: one is picked up and moved to its place. Told of the new order at each move.
         */
                fun reorderList(title: CharSequence?, items: List<OptionItem>?, onReorder: OnReorder?): OptionCategory =
            OptionCategory(-1, TYPE_REORDER_LIST, title, items, null, onReorder, true, null)

                fun longText(title: CharSequence?, item: OptionItem): OptionCategory = longText(title, item, true)

        /**
         * @param isLinkified its addresses and time codes are links (e.g. not in JSON, where a name like OMX.google reads as one)
         */
                fun longText(title: CharSequence?, item: OptionItem, isLinkified: Boolean): OptionCategory =
            OptionCategory(-1, TYPE_LONG_TEXT, title, Collections.singletonList(item), null, null, isLinkified, null)

                fun chat(title: CharSequence?, item: OptionItem): OptionCategory =
            OptionCategory(-1, TYPE_CHAT, title, Collections.singletonList(item), null, null, true, null)

        /**
         * @param subtitle on its own line under the title (e.g. the number of comments), null for none
         */
                fun comments(title: CharSequence?, subtitle: CharSequence?, item: OptionItem): OptionCategory =
            OptionCategory(-1, TYPE_COMMENTS, title, Collections.singletonList(item), null, null, true, subtitle)

                fun singleSwitch(item: OptionItem): OptionCategory {
            val items = ArrayList<OptionItem>()
            items.add(item)
            return OptionCategory(-1, TYPE_SINGLE_SWITCH, null, items, null, null, true, null)
        }

                fun singleButton(item: OptionItem): OptionCategory {
            val items = ArrayList<OptionItem>()
            items.add(item)
            return OptionCategory(-1, TYPE_SINGLE_BUTTON, null, items, null, null, true, null)
        }

                fun from(id: Int, type: Int, title: CharSequence?, options: List<OptionItem>?): OptionCategory =
            OptionCategory(id, type, title, options, null, null, true, null)

                fun from(id: Int, type: Int, title: CharSequence?, option: OptionItem): OptionCategory =
            OptionCategory(id, type, title, Collections.singletonList(option), null, null, true, null)
    }
}
