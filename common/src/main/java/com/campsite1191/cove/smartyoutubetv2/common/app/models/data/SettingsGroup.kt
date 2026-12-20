package com.campsite1191.cove.smartyoutubetv2.common.app.models.data

class SettingsGroup {
    private var mItems: List<SettingsItem>? = null
    private var mCategory: BrowseSection? = null

    val items: List<SettingsItem>?
        get() = mItems

    fun getCategory(): BrowseSection? = mCategory

    fun isEmpty(): Boolean = mItems.isNullOrEmpty()

    fun getTitle(): String? = mCategory!!.getTitle()

    companion object {
        @JvmStatic
        fun from(items: List<SettingsItem>?, category: BrowseSection?): SettingsGroup {
            val settingsGroup = SettingsGroup()
            settingsGroup.mItems = items
            settingsGroup.mCategory = category

            return settingsGroup
        }
    }
}
