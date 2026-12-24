package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The Player section of the settings, as cards on its own screen. General is a screen of cards too: the player settings panel, broken up.
 */
@Singleton
class PlayerSectionSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val mSettingsCardsPresenter: SettingsCardsPresenter,
    private val mPlayerSettingsPresenter: PlayerSettingsPresenter,
    private val mSubtitleSettingsPresenter: SubtitleSettingsPresenter,
    private val mAutoFrameRateSettingsPresenter: AutoFrameRateSettingsPresenter,
    private val mPlayerGeneralSettingsPresenter: PlayerGeneralSettingsPresenter
) : BasePresenter<Void>(context),
    SettingsCardsPresenter.Cards {

    fun show() {
        mSettingsCardsPresenter.show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_player)

    override fun getItems(context: Context): List<SettingsItem> {
        // The caller's context localizes the rows and the panels they open (see BasePresenter.context)
        mPlayerSettingsPresenter.context = context
        mSubtitleSettingsPresenter.context = context
        mAutoFrameRateSettingsPresenter.context = context
        mPlayerGeneralSettingsPresenter.context = context
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.settings_general),
                Runnable { mPlayerGeneralSettingsPresenter.show() },
                R.drawable.settings_general
            ).withCards(mPlayerGeneralSettingsPresenter)
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_video),
                Runnable { mPlayerSettingsPresenter.showVideo() },
                R.drawable.settings_video
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendVideoRows(rows) }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_audio),
                Runnable { mPlayerSettingsPresenter.showAudio() },
                R.drawable.settings_audio
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendAudioRows(rows) }).markRebuildable()
        )
        // Don't add afr support check here.
        // Users want even fake afr settings.
        items.add(
            SettingsItem(
                context.getString(R.string.auto_frame_rate),
                Runnable { mAutoFrameRateSettingsPresenter.show() },
                R.drawable.settings_afr
            ).withPanel(settingsPanel { rows -> mAutoFrameRateSettingsPresenter.appendRows(rows) })
                .withDescription(context.getString(R.string.card_desc_auto_frame_rate)).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.subtitle_category_title),
                Runnable { mSubtitleSettingsPresenter.show() },
                R.drawable.settings_subtitles
            ).withPanel(settingsPanel { rows -> mSubtitleSettingsPresenter.appendRows(rows) }).markRebuildable()
        )

        return items
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
