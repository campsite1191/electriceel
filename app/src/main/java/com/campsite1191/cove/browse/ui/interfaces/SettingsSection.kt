package com.campsite1191.cove.browse.ui.interfaces

import com.campsite1191.cove.model.SettingsGroup

interface SettingsSection : Section {
    fun update(items: SettingsGroup)
}
