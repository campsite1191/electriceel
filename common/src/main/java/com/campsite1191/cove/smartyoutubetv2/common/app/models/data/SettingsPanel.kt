package com.campsite1191.cove.smartyoutubetv2.common.app.models.data

import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionCategory

/**
 * What a settings panel has: its rows, as they're shown. The panel shows them (e.g. PlayerSettingsPresenter.showVideo appends them
 * to the dialog, then shows it), and the settings search reads them (see SettingsCatalog), as a settings screen of Android is
 * declared once, then both shown and indexed.<br/>
 * Only appends: nothing is shown, held, started or saved as they're made.
 */
interface SettingsPanel {
    fun appendRows(rows: SettingsRows)

    companion object {
        /**
         * Its rows, without showing them
         */
        @JvmStatic
        fun collect(panel: SettingsPanel): List<OptionCategory> {
            val categories = ArrayList<OptionCategory>()
            panel.appendRows { categories.add(it) }
            return categories
        }
    }
}
