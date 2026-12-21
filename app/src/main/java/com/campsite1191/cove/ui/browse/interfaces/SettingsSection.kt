package com.campsite1191.cove.ui.browse.interfaces

import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsGroup

interface SettingsSection : Section {
    fun update(items: SettingsGroup)
}
