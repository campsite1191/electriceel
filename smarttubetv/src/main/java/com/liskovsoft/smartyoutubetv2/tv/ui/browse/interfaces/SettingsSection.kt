package com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces

import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup

interface SettingsSection : Section {
    fun update(items: SettingsGroup)
}
