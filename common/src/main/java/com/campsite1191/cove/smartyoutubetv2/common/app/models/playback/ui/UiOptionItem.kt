package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui

import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem
import java.util.ArrayList

class UiOptionItem : OptionItem {
    private var mId = 0
    private var mTitle: CharSequence? = null
    private var mDescription: CharSequence? = null
    private var mIsSelected = false
    private var mFormat: FormatItem? = null
    private var mCallback: OptionCallback? = null
    private var mData: Any? = null
    private var mRequiredItems: Array<OptionItem>? = null
    private var mRadioItems: Array<OptionItem>? = null
    private var mDisabledBy: OptionItem? = null
    private var mIsEnabled = true
    private var mIsNote = false
    private var mSummaryLines = 0
    private var mIsSeparator = false
    private var mIsLabel = false
    private var mIsMenu = false
    private var mPanel: SettingsPanel? = null
    private var mIsToggle = false
    private var mSelectAllItems: Array<OptionItem>? = null
    private var mChatReceiver: ChatReceiver? = null
    private var mCommentsReceiver: CommentsReceiver? = null
    private var mOnDescriptionChange: Runnable? = null
    private var mBusyState: BusyState? = null
    private var mIconUrl: String? = null
    private var mSwatchId = -1

    override fun getId(): Int = mId

    override fun getTitle(): CharSequence? = mTitle

    override fun getDescription(): CharSequence? = mDescription

    override fun setDescription(description: CharSequence?) {
        mDescription = description

        mOnDescriptionChange?.run()
    }

    override fun setOnDescriptionChange(onChange: Runnable?) {
        mOnDescriptionChange = onChange
    }

    override fun setBusyState(state: BusyState?) {
        mBusyState = state
    }

    override fun getBusyState(): BusyState? = mBusyState

    override fun isSelected(): Boolean = mIsSelected

    override fun onSelect(isSelected: Boolean) {
        mIsSelected = isSelected

        mCallback?.onSelect(this)
    }

    override fun setSelected(isSelected: Boolean) {
        mIsSelected = isSelected
    }

    override fun getData(): Any? = mData

    override fun setRequired(vararg items: OptionItem) {
        if (items.isEmpty()) {
            mRequiredItems = null
        }

        @Suppress("UNCHECKED_CAST")
        mRequiredItems = items as Array<OptionItem>
    }

    override fun getRequired(): Array<OptionItem>? = mRequiredItems

    override fun setRadio(vararg items: OptionItem) {
        if (items.isEmpty()) {
            mRadioItems = null
        }

        @Suppress("UNCHECKED_CAST")
        mRadioItems = items as Array<OptionItem>
    }

    override fun getRadio(): Array<OptionItem>? = mRadioItems

    override fun setDisabledBy(item: OptionItem?) {
        mDisabledBy = item
    }

    override fun getDisabledBy(): OptionItem? = mDisabledBy

    override fun setEnabled(isEnabled: Boolean) {
        mIsEnabled = isEnabled
    }

    override fun isEnabled(): Boolean = mIsEnabled

    override fun setNote(isNote: Boolean) {
        mIsNote = isNote
    }

    override fun isNote(): Boolean = mIsNote

    override fun setSummaryLines(lines: Int) {
        mSummaryLines = lines
    }

    override fun getSummaryLines(): Int = mSummaryLines

    override fun setSeparator(isSeparator: Boolean) {
        mIsSeparator = isSeparator
    }

    override fun isSeparator(): Boolean = mIsSeparator

    override fun setLabel(isLabel: Boolean) {
        mIsLabel = isLabel
    }

    override fun isLabel(): Boolean = mIsLabel

    override fun setMenu(isMenu: Boolean) {
        mIsMenu = isMenu
    }

    override fun isMenu(): Boolean = mIsMenu

    override fun setPanel(panel: SettingsPanel?) {
        mPanel = panel
    }

    override fun getPanel(): SettingsPanel? = mPanel

    override fun setToggle(isToggle: Boolean) {
        mIsToggle = isToggle
    }

    override fun isToggle(): Boolean = mIsToggle

    override fun setSelectAll(vararg items: OptionItem) {
        @Suppress("UNCHECKED_CAST")
        mSelectAllItems = if (items.isNotEmpty()) items as Array<OptionItem> else null
    }

    override fun getSelectAll(): Array<OptionItem>? = mSelectAllItems

    override fun setIconUrl(iconUrl: String?) {
        mIconUrl = iconUrl
    }

    override fun getIconUrl(): String? = mIconUrl

    override fun setSwatchId(swatchId: Int) {
        mSwatchId = swatchId
    }

    override fun getSwatchId(): Int = mSwatchId

    override fun getChatReceiver(): ChatReceiver? = mChatReceiver

    override fun getCommentsReceiver(): CommentsReceiver? = mCommentsReceiver

    companion object {
        @JvmStatic
        fun from(formats: List<FormatItem>?, callback: OptionCallback?): MutableList<OptionItem>? = from(formats, callback, null)

        @JvmStatic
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

        @JvmStatic
        fun from(format: FormatItem?, callback: OptionCallback?): OptionItem? = from(format, callback, null)

        @JvmStatic
        fun from(format: FormatItem?, callback: OptionCallback?, defaultTitle: String?): OptionItem? {
            if (format == null) {
                return null
            }

            val uiOptionItem = UiOptionItem()

            uiOptionItem.mTitle = if (format.isDefault) defaultTitle else format.title
            uiOptionItem.mIsSelected = format.isSelected
            uiOptionItem.mFormat = format
            uiOptionItem.mCallback = callback

            return uiOptionItem
        }

        /**
         * A row of a format that isn't one of the player's tracks, titled and checked as given: e.g. "Original language" (see
         * PlayerUIController#addOriginalOption). Its format is read back as a track's row's is (see #toFormat).
         */
        @JvmStatic
        fun from(format: FormatItem?, title: CharSequence?, isChecked: Boolean, callback: OptionCallback?): OptionItem {
            val uiOptionItem = UiOptionItem()

            uiOptionItem.mTitle = title
            uiOptionItem.mIsSelected = isChecked
            uiOptionItem.mFormat = format
            uiOptionItem.mCallback = callback

            return uiOptionItem
        }

        /**
         * A row that opens a menu of its own (a list, a QR code, a text): shown with a chevron on the pages, as the rows of the lists
         * are (see OptionItem#setMenu)
         */
        @JvmStatic
        fun menu(item: OptionItem): OptionItem {
            item.setMenu(true)
            return item
        }

        @JvmStatic
        fun from(title: CharSequence?): OptionItem = from(title, null as OptionCallback?)

        @JvmStatic
        fun from(title: CharSequence?, callback: OptionCallback?): OptionItem = from(title, callback, false)

        @JvmStatic
        fun from(title: CharSequence?, description: CharSequence?, callback: OptionCallback?): OptionItem =
            from(title, description, callback, false)

        @JvmStatic
        fun from(title: CharSequence?, callback: OptionCallback?, isChecked: Boolean): OptionItem =
            from(title, callback, isChecked, null)

        @JvmStatic
        fun from(title: CharSequence?, description: CharSequence?, callback: OptionCallback?, isChecked: Boolean): OptionItem =
            from(title, description, callback, isChecked, null)

        @JvmStatic
        fun from(title: CharSequence?, callback: OptionCallback?, isChecked: Boolean, data: Any?): OptionItem =
            from(title, null, callback, isChecked, data)

        @JvmStatic
        fun from(
            title: CharSequence?,
            description: CharSequence?,
            callback: OptionCallback?,
            isChecked: Boolean,
            data: Any?
        ): OptionItem {
            val uiOptionItem = UiOptionItem()

            uiOptionItem.mTitle = title
            uiOptionItem.mDescription = description
            uiOptionItem.mIsSelected = isChecked
            uiOptionItem.mCallback = callback
            uiOptionItem.mData = data

            return uiOptionItem
        }

        @JvmStatic
        fun from(title: CharSequence?, chatReceiver: ChatReceiver?): OptionItem {
            val uiOptionItem = UiOptionItem()
            uiOptionItem.mTitle = title
            uiOptionItem.mChatReceiver = chatReceiver

            return uiOptionItem
        }

        @JvmStatic
        fun from(title: CharSequence?, commentsReceiver: CommentsReceiver?): OptionItem {
            val uiOptionItem = UiOptionItem()
            uiOptionItem.mTitle = title
            uiOptionItem.mCommentsReceiver = commentsReceiver

            return uiOptionItem
        }

        @JvmStatic
        fun toFormat(option: OptionItem?): FormatItem? {
            if (option is UiOptionItem) {
                return option.mFormat
            }

            return null
        }
    }
}
