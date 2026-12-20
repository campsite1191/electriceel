package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter

/**
 * The Player section of the settings, as cards on its own screen. General is a screen of cards too: the player settings panel, broken up.
 */
class PlayerSectionSettingsPresenter private constructor(context: Context) :
    BasePresenter<Void>(context), SettingsCardsPresenter.Cards {

    fun show() {
        SettingsCardsPresenter.instance(context!!).show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_player)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.settings_general),
                Runnable { PlayerGeneralSettingsPresenter.instance(context!!).show() },
                R.drawable.settings_general
            ).setCards(PlayerGeneralSettingsPresenter.instance(context!!))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_video),
                Runnable { PlayerSettingsPresenter.instance(context!!).showVideo() },
                R.drawable.settings_video
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendVideoRows(rows) }).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_audio),
                Runnable { PlayerSettingsPresenter.instance(context!!).showAudio() },
                R.drawable.settings_audio
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendAudioRows(rows) }).setRebuildable()
        )
        // Don't add afr support check here.
        // Users want even fake afr settings.
        items.add(
            SettingsItem(
                context.getString(R.string.auto_frame_rate),
                Runnable { AutoFrameRateSettingsPresenter.instance(context!!).show() },
                R.drawable.settings_afr
            ).setPanel(settingsPanel { rows -> AutoFrameRateSettingsPresenter.instance(context!!).appendRows(rows) })
                .setDescription(context.getString(R.string.card_desc_auto_frame_rate)).setRebuildable()
        )
        items.add(
            SettingsItem(
                context.getString(R.string.subtitle_category_title),
                Runnable { SubtitleSettingsPresenter.instance(context!!).show() },
                R.drawable.settings_subtitles
            ).setPanel(settingsPanel { rows -> SubtitleSettingsPresenter.instance(context!!).appendRows(rows) }).setRebuildable()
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
