package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter

/**
 * The Content Filtering section of the settings, as cards on its own screen
 */
class ContentFilteringSettingsPresenter private constructor(context: Context) :
    BasePresenter<Void>(context), SettingsCardsPresenter.Cards {

    fun show() {
        SettingsCardsPresenter.instance(context!!).show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_content_filtering)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.content_filtering_filtering),
                Runnable { FilteringSettingsPresenter.instance(context!!).show() },
                R.drawable.settings_content_filtering
            ).setPanel(settingsPanel { rows -> FilteringSettingsPresenter.instance(context!!).appendRows(rows) })
                .setDescription(context.getString(R.string.card_desc_filtering))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.hide_unwanted_content),
                Runnable { HideContentSettingsPresenter.instance(context!!).show() },
                R.drawable.settings_hide_content
            ).setPanel(settingsPanel { rows -> HideContentSettingsPresenter.instance(context!!).appendRows(rows) })
                .setDescription(context.getString(R.string.card_desc_hide_content))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.content_block_provider),
                Runnable { SponsorBlockSettingsPresenter.instance(context!!).show() },
                R.drawable.settings_block
            ).setPanel(settingsPanel { rows -> SponsorBlockSettingsPresenter.instance(context!!).appendRows(rows) })
                .setDescription(context.getString(R.string.card_desc_sponsorblock))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.aislist_provider),
                Runnable { AiSListSettingsPresenter.instance(context!!).show() },
                R.drawable.settings_aislist
            ).setPanel(settingsPanel { rows -> AiSListSettingsPresenter.instance(context!!).appendRows(rows) })
                .setDescription(context.getString(R.string.card_desc_aislist))
        )

        // Each card only builds its panel: shown again unseen when settings change under it (see SettingsItem.setRebuildable)
        for (item in items) {
            item.setRebuildable()
        }

        return items
    }

    companion object {
        @JvmStatic
        fun instance(context: Context): ContentFilteringSettingsPresenter = ContentFilteringSettingsPresenter(context)
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
