package com.campsite1191.cove.model

class SettingsGroup {
    var items: List<SettingsItem>? = null
        private set
    var category: BrowseSection? = null
        private set

    companion object {
        fun from(items: List<SettingsItem>?, category: BrowseSection?): SettingsGroup {
            val settingsGroup = SettingsGroup()
            settingsGroup.items = items
            settingsGroup.category = category

            return settingsGroup
        }
    }
}
