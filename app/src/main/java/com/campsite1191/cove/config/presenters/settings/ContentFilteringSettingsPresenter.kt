package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.di.SettingsCardsEntryPoint
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The Content Filtering section of the settings, as cards on its own screen
 */
@Singleton
class ContentFilteringSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val mSponsorBlockSettingsPresenter: SponsorBlockSettingsPresenter,
    private val mAiSListSettingsPresenter: AiSListSettingsPresenter,
    private val mSectionFilterSettingsPresenter: SectionFilterSettingsPresenter,
    private val mFilteringSettingsPresenter: FilteringSettingsPresenter,
    private val mHideContentSettingsPresenter: HideContentSettingsPresenter
) : BasePresenter<Void>(context),
    SettingsCardsPresenter.Cards {

    fun show() {
        SettingsCardsEntryPoint.from(context!!).show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_content_filtering)

    override fun getItems(context: Context): List<SettingsItem> {
        // The cards' context localizes the panels they open (see BasePresenter.context)
        mFilteringSettingsPresenter.context = context
        // The card's context localizes the panel it opens (see BasePresenter.context)
        mHideContentSettingsPresenter.context = context
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.content_filtering_filtering),
                Runnable { mFilteringSettingsPresenter.show() },
                R.drawable.settings_content_filtering
            ).withPanel(settingsPanel { rows -> mFilteringSettingsPresenter.appendRows(rows) })
                .withDescription(context.getString(R.string.card_desc_filtering))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.hide_unwanted_content),
                Runnable { mHideContentSettingsPresenter.show() },
                R.drawable.settings_hide_content
            ).withPanel(settingsPanel { rows -> mHideContentSettingsPresenter.appendRows(rows) })
                .withDescription(context.getString(R.string.card_desc_hide_content))
        )
        // The card's context localizes the panel it opens (see BasePresenter.context)
        mSponsorBlockSettingsPresenter.context = context
        items.add(
            SettingsItem(
                context.getString(R.string.content_block_provider),
                Runnable { mSponsorBlockSettingsPresenter.show() },
                R.drawable.settings_block
            ).withPanel(
                settingsPanel { rows -> mSponsorBlockSettingsPresenter.appendRows(rows) }
            )
                .withDescription(context.getString(R.string.card_desc_sponsorblock))
        )
        // The card's context localizes the panels it opens (see BasePresenter.context)
        mAiSListSettingsPresenter.context = context
        items.add(
            SettingsItem(
                context.getString(R.string.aislist_provider),
                Runnable { mAiSListSettingsPresenter.show() },
                R.drawable.settings_aislist
            ).withPanel(settingsPanel { rows -> mAiSListSettingsPresenter.appendRows(rows) })
                .withDescription(context.getString(R.string.card_desc_aislist))
        )

        // Each card only builds its panel: shown again unseen when settings change under it (see SettingsItem.setRebuildable)
        for (item in items) {
            item.markRebuildable()
        }

        return items
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
