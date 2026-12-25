package com.campsite1191.cove.playback.models.ui

import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem

class UiOptionItem : OptionItem {
    private var idValue = 0
    private var titleValue: CharSequence? = null
    private var descriptionValue: CharSequence? = null
    private var isSelectedValue = false
    private var formatValue: FormatItem? = null
    private var callback: OptionCallback? = null
    private var dataValue: Any? = null
    private var requiredItems: Array<OptionItem>? = null
    private var radioItems: Array<OptionItem>? = null
    private var disabledByValue: OptionItem? = null
    private var isEnabledValue = true
    private var isNoteValue = false
    private var summaryLinesValue = 0
    private var isSeparatorValue = false
    private var isLabelValue = false
    private var isMenuValue = false
    private var panelValue: SettingsPanel? = null
    private var isToggleValue = false
    private var selectAllItems: Array<OptionItem>? = null
    private var chatReceiverValue: ChatReceiver? = null
    private var commentsReceiverValue: CommentsReceiver? = null
    private var onDescriptionChange: Runnable? = null
    private var busyStateValue: BusyState? = null
    private var iconUrlValue: String? = null
    private var swatchIdValue = -1

    override val id: Int get() = idValue

    override val titleProp: CharSequence? get() = titleValue

    override val description: CharSequence? get() = descriptionValue

    override fun updateDescription(description: CharSequence?) {
        descriptionValue = description

        onDescriptionChange?.run()
    }

    override fun updateOnDescriptionChange(onChange: Runnable?) {
        onDescriptionChange = onChange
    }

    override fun updateBusyState(state: BusyState?) {
        busyStateValue = state
    }

    override val busyState: BusyState? get() = busyStateValue

    override fun isSelected(): Boolean = isSelectedValue

    override fun onSelect(isSelected: Boolean) {
        isSelectedValue = isSelected

        callback?.onSelect(this)
    }

    override fun updateSelected(isSelected: Boolean) {
        isSelectedValue = isSelected
    }

    override val dataProp: Any? get() = dataValue

    override fun setRequired(vararg items: OptionItem) {
        if (items.isEmpty()) {
            requiredItems = null
        }

        @Suppress("UNCHECKED_CAST")
        requiredItems = items as Array<OptionItem>
    }

    override val required: Array<OptionItem>? get() = requiredItems

    override fun setRadio(vararg items: OptionItem) {
        if (items.isEmpty()) {
            radioItems = null
        }

        @Suppress("UNCHECKED_CAST")
        radioItems = items as Array<OptionItem>
    }

    override val radio: Array<OptionItem>? get() = radioItems

    override fun updateDisabledBy(item: OptionItem?) {
        disabledByValue = item
    }

    override val disabledBy: OptionItem? get() = disabledByValue

    override fun updateEnabled(isEnabled: Boolean) {
        isEnabledValue = isEnabled
    }

    override fun isEnabled(): Boolean = isEnabledValue

    override fun updateNote(isNote: Boolean) {
        isNoteValue = isNote
    }

    override fun isNote(): Boolean = isNoteValue

    override fun updateSummaryLines(lines: Int) {
        summaryLinesValue = lines
    }

    override val summaryLines: Int get() = summaryLinesValue

    override fun updateSeparator(isSeparator: Boolean) {
        isSeparatorValue = isSeparator
    }

    override fun isSeparator(): Boolean = isSeparatorValue

    override fun updateLabel(isLabel: Boolean) {
        isLabelValue = isLabel
    }

    override fun isLabel(): Boolean = isLabelValue

    override fun updateMenu(isMenu: Boolean) {
        isMenuValue = isMenu
    }

    override fun isMenu(): Boolean = isMenuValue

    override fun updatePanel(panel: SettingsPanel?) {
        panelValue = panel
    }

    override val panel: SettingsPanel? get() = panelValue

    override fun updateToggle(isToggle: Boolean) {
        isToggleValue = isToggle
    }

    override fun isToggle(): Boolean = isToggleValue

    override fun setSelectAll(vararg items: OptionItem) {
        @Suppress("UNCHECKED_CAST")
        selectAllItems = if (items.isNotEmpty()) items as Array<OptionItem> else null
    }

    override val selectAll: Array<OptionItem>? get() = selectAllItems

    override fun updateIconUrl(iconUrl: String?) {
        iconUrlValue = iconUrl
    }

    override val iconUrl: String? get() = iconUrlValue

    override fun updateSwatchId(swatchId: Int) {
        swatchIdValue = swatchId
    }

    override val swatchId: Int get() = swatchIdValue

    override val chatReceiver: ChatReceiver? get() = chatReceiverValue

    override val commentsReceiver: CommentsReceiver? get() = commentsReceiverValue

    companion object {
        fun from(formats: List<FormatItem>?, callback: OptionCallback?): MutableList<OptionItem>? = from(formats, callback, null)

        fun from(formats: List<FormatItem>?, callback: OptionCallback?, defaultTitle: String?): MutableList<OptionItem>? {
            if (formats == null) {
                return null
            }

            val options = ArrayList<OptionItem>()

            for (format in formats) {
                options.add(from(format, callback, defaultTitle) ?: continue)
            }

            return options
        }

        fun from(format: FormatItem?, callback: OptionCallback?): OptionItem? = from(format, callback, null)

        fun from(format: FormatItem?, callback: OptionCallback?, defaultTitle: String?): OptionItem? {
            if (format == null) {
                return null
            }

            val uiOptionItem = UiOptionItem()

            uiOptionItem.titleValue = if (format.isDefault) defaultTitle else format.title
            uiOptionItem.isSelectedValue = format.isSelected
            uiOptionItem.formatValue = format
            uiOptionItem.callback = callback

            return uiOptionItem
        }

        /**
         * A row of a format that isn't one of the player's tracks, titled and checked as given: e.g. "Original language" (see
         * PlayerUIController#addOriginalOption). Its format is read back as a track's row's is (see #toFormat).
         */
        fun from(format: FormatItem?, title: CharSequence?, isChecked: Boolean, callback: OptionCallback?): OptionItem {
            val uiOptionItem = UiOptionItem()

            uiOptionItem.titleValue = title
            uiOptionItem.isSelectedValue = isChecked
            uiOptionItem.formatValue = format
            uiOptionItem.callback = callback

            return uiOptionItem
        }

        /**
         * A row that opens a menu of its own (a list, a QR code, a text): shown with a chevron on the pages, as the rows of the lists
         * are (see OptionItem#setMenu)
         */
        fun menu(item: OptionItem): OptionItem {
            item.updateMenu(true)
            return item
        }

        fun from(title: CharSequence?): OptionItem = from(title, null as OptionCallback?)

        fun from(title: CharSequence?, callback: OptionCallback?): OptionItem = from(title, callback, false)

        fun from(title: CharSequence?, description: CharSequence?, callback: OptionCallback?): OptionItem = from(title, description, callback, false)

        fun from(title: CharSequence?, callback: OptionCallback?, isChecked: Boolean): OptionItem = from(title, callback, isChecked, null)

        fun from(title: CharSequence?, description: CharSequence?, callback: OptionCallback?, isChecked: Boolean): OptionItem = from(title, description, callback, isChecked, null)

        fun from(title: CharSequence?, callback: OptionCallback?, isChecked: Boolean, data: Any?): OptionItem = from(title, null, callback, isChecked, data)

        fun from(
            title: CharSequence?,
            description: CharSequence?,
            callback: OptionCallback?,
            isChecked: Boolean,
            data: Any?
        ): OptionItem {
            val uiOptionItem = UiOptionItem()

            uiOptionItem.titleValue = title
            uiOptionItem.descriptionValue = description
            uiOptionItem.isSelectedValue = isChecked
            uiOptionItem.callback = callback
            uiOptionItem.dataValue = data

            return uiOptionItem
        }

        fun from(title: CharSequence?, chatReceiver: ChatReceiver?): OptionItem {
            val uiOptionItem = UiOptionItem()
            uiOptionItem.titleValue = title
            uiOptionItem.chatReceiverValue = chatReceiver

            return uiOptionItem
        }

        fun from(title: CharSequence?, commentsReceiver: CommentsReceiver?): OptionItem {
            val uiOptionItem = UiOptionItem()
            uiOptionItem.titleValue = title
            uiOptionItem.commentsReceiverValue = commentsReceiver

            return uiOptionItem
        }

        fun toFormat(option: OptionItem?): FormatItem? {
            if (option is UiOptionItem) {
                return option.formatValue
            }

            return null
        }
    }
}
