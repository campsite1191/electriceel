package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.di.AutoFrameRateSettingsPresenterEntryPoint
import com.campsite1191.cove.di.SettingsCardsEntryPoint
import com.campsite1191.cove.di.PlayerGeneralSettingsPresenterEntryPoint
import com.campsite1191.cove.di.PlayerSettingsPresenterEntryPoint
import com.campsite1191.cove.di.SubtitleSettingsPresenterEntryPoint
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import com.campsite1191.cove.presenter.base.BasePresenter

/**
 * The Player section of the settings, as cards on its own screen. General is a screen of cards too: the player settings panel, broken up.
 */
class PlayerSectionSettingsPresenter private constructor(context: Context) :
    BasePresenter<Void>(context), SettingsCardsPresenter.Cards {

    fun show() {
        SettingsCardsEntryPoint.from(context!!).show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_player)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        val playerSettingsPresenter = PlayerSettingsPresenterEntryPoint.from(context)
        val subtitleSettingsPresenter = SubtitleSettingsPresenterEntryPoint.from(context)
        val autoFrameRateSettingsPresenter = AutoFrameRateSettingsPresenterEntryPoint.from(context)
        val playerGeneralSettingsPresenter = PlayerGeneralSettingsPresenterEntryPoint.from(context)
        items.add(
            SettingsItem(
                context.getString(R.string.settings_general),
                Runnable { playerGeneralSettingsPresenter.show() },
                R.drawable.settings_general
            ).setCards(playerGeneralSettingsPresenter)
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_video),
                Runnable { playerSettingsPresenter.showVideo() },
                R.drawable.settings_video
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendVideoRows(rows) }).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_audio),
                Runnable { playerSettingsPresenter.showAudio() },
                R.drawable.settings_audio
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendAudioRows(rows) }).setRebuildable()
        )
        // Don't add afr support check here.
        // Users want even fake afr settings.
        items.add(
            SettingsItem(
                context.getString(R.string.auto_frame_rate),
                Runnable { autoFrameRateSettingsPresenter.show() },
                R.drawable.settings_afr
            ).setPanel(settingsPanel { rows -> autoFrameRateSettingsPresenter.appendRows(rows) })
                .setDescription(context.getString(R.string.card_desc_auto_frame_rate)).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.subtitle_category_title),
                Runnable { subtitleSettingsPresenter.show() },
                R.drawable.settings_subtitles
            ).setPanel(settingsPanel { rows -> subtitleSettingsPresenter.appendRows(rows) }).setRebuildable()
        )

        return items
    }

    companion object {
        @JvmStatic
        fun instance(context: Context): PlayerSectionSettingsPresenter = PlayerSectionSettingsPresenter(context)
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
