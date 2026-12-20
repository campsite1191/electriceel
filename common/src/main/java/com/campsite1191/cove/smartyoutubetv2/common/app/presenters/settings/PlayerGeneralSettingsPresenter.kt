package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter

/**
 * The General card of the Player settings: the cards of the player settings on their own screen (Player - General).
 * It was the Options card, the general settings panel was broken up into it.
 */
class PlayerGeneralSettingsPresenter private constructor(context: Context) :
    BasePresenter<Void>(context), SettingsCardsPresenter.Cards {

    fun show() {
        SettingsCardsPresenter.instance(context!!).show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_general)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.player_ui_hide_behavior),
                Runnable { PlayerSettingsPresenter.instance(context!!).showUIAutoHide() },
                R.drawable.settings_auto_hide_ui
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendUIAutoHideRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_button_options),
                Runnable { PlayerSettingsPresenter.instance(context!!).showButtons() },
                R.drawable.settings_player_buttons
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendButtonsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_show_options),
                Runnable { PlayerSettingsPresenter.instance(context!!).showShows() },
                R.drawable.settings_show
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendShowsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_places),
                Runnable { PlayerSettingsPresenter.instance(context!!).showPlaces() },
                R.drawable.settings_place_left
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendPlacesRows(rows) })
                .setDescription(context.getString(R.string.card_desc_places))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_seek_options),
                Runnable { PlayerSettingsPresenter.instance(context!!).showSeeks() },
                R.drawable.settings_seek
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendSeeksRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_misc_options),
                Runnable { PlayerSettingsPresenter.instance(context!!).showMisc() },
                R.drawable.settings_misc
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendMiscRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.player_network_stack),
                Runnable { PlayerSettingsPresenter.instance(context!!).showNetworkEngine() },
                R.drawable.settings_network_engine
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendNetworkEngineRows(rows) })
                .setDescription(context.getString(R.string.card_desc_network_engine))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.client_order),
                Runnable { PlayerSettingsPresenter.instance(context!!).showClientOrder() },
                R.drawable.settings_client_order
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendClientOrderRows(rows) })
                .setDescription(context.getString(R.string.card_desc_client_order))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.player_pixel_ratio),
                Runnable { PlayerSettingsPresenter.instance(context!!).showPixelRatio() },
                R.drawable.settings_pixel_ratio
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendPixelRatioRows(rows) })
                .setDescription(context.getString(R.string.card_desc_pixel_ratio))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.action_repeat_mode),
                Runnable { PlayerSettingsPresenter.instance(context!!).showPlaybackMode() },
                R.drawable.settings_playback_mode
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendPlaybackModeRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.music_autoplay),
                Runnable { PlayerSettingsPresenter.instance(context!!).showMusicAutoplay() },
                R.drawable.settings_music_autoplay
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendMusicAutoplayRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_time_options),
                Runnable { PlayerSettingsPresenter.instance(context!!).showTime() },
                R.drawable.settings_time
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendTimeRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.player_tweaks),
                Runnable { PlayerSettingsPresenter.instance(context!!).showDeveloper() },
                R.drawable.settings_developer
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendDeveloperRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_disable_options),
                Runnable { PlayerSettingsPresenter.instance(context!!).showDisables() },
                R.drawable.settings_disable
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendDisablesRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_unlock_options),
                Runnable { PlayerSettingsPresenter.instance(context!!).showUnlocks() },
                R.drawable.settings_unlock
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendUnlocksRows(rows) })
                .setDescription(context.getString(R.string.card_desc_unlock))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_frame_options),
                Runnable { PlayerSettingsPresenter.instance(context!!).showFrameDrops() },
                R.drawable.settings_frame
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendFrameDropsRows(rows) })
                .setDescription(context.getString(R.string.card_desc_frame))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_fix_options),
                Runnable { PlayerSettingsPresenter.instance(context!!).showFixes() },
                R.drawable.settings_fix
            ).setPanel(settingsPanel { rows -> PlayerSettingsPresenter.instance(context!!).appendFixesRows(rows) })
                .setDescription(context.getString(R.string.card_desc_fix))
        )

        // Each card only builds its panel: shown again unseen when settings change under it (see SettingsItem.setRebuildable)
        for (item in items) {
            item.setRebuildable()
        }

        return items
    }

    companion object {
        @JvmStatic
        fun instance(context: Context): PlayerGeneralSettingsPresenter = PlayerGeneralSettingsPresenter(context)
    }
}

private fun settingsPanel(block: (SettingsRows) -> Unit): SettingsPanel = object : SettingsPanel {
    override fun appendRows(rows: SettingsRows) = block(rows)
}
