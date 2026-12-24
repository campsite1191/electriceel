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
    private val settingsCardsPresenter: SettingsCardsPresenter,
    private val playerSettingsPresenter: PlayerSettingsPresenter,
    private val subtitleSettingsPresenter: SubtitleSettingsPresenter,
    private val autoFrameRateSettingsPresenter: AutoFrameRateSettingsPresenter,
    private val playerGeneralSettingsPresenter: PlayerGeneralSettingsPresenter
) : BasePresenter<Void>(context),
    SettingsCardsPresenter.Cards {

    fun show() {
        settingsCardsPresenter.show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_player)

    override fun getItems(context: Context): List<SettingsItem> {
        // The caller's context localizes the rows and the panels they open (see BasePresenter.context)
        playerSettingsPresenter.context = context
        subtitleSettingsPresenter.context = context
        autoFrameRateSettingsPresenter.context = context
        playerGeneralSettingsPresenter.context = context
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.settings_general),
                Runnable { playerGeneralSettingsPresenter.show() },
                R.drawable.settings_general
            ).withCards(playerGeneralSettingsPresenter)
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_video),
                Runnable { playerSettingsPresenter.showVideo() },
                R.drawable.settings_video
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendVideoRows(rows) }).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_audio),
                Runnable { playerSettingsPresenter.showAudio() },
                R.drawable.settings_audio
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendAudioRows(rows) }).markRebuildable()
        )
        // Don't add afr support check here.
        // Users want even fake afr settings.
        items.add(
            SettingsItem(
                context.getString(R.string.auto_frame_rate),
                Runnable { autoFrameRateSettingsPresenter.show() },
                R.drawable.settings_afr
            ).withPanel(settingsPanel { rows -> autoFrameRateSettingsPresenter.appendRows(rows) })
                .withDescription(context.getString(R.string.card_desc_auto_frame_rate)).markRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.subtitle_category_title),
                Runnable { subtitleSettingsPresenter.show() },
                R.drawable.settings_subtitles
            ).withPanel(settingsPanel { rows -> subtitleSettingsPresenter.appendRows(rows) }).markRebuildable()
        )

        return items
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
