package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.di.SettingsCardsEntryPoint
import com.campsite1191.cove.di.PlayerSettingsPresenterEntryPoint
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import com.campsite1191.cove.presenter.base.BasePresenter

/**
 * The General card of the Player settings: the cards of the player settings on their own screen (Player - General).
 * It was the Options card, the general settings panel was broken up into it.
 */
class PlayerGeneralSettingsPresenter private constructor(context: Context) :
    BasePresenter<Void>(context), SettingsCardsPresenter.Cards {

    fun show() {
        SettingsCardsEntryPoint.from(context!!).show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_general)

    override fun getItems(context: Context): List<SettingsItem> {
        val items = mutableListOf<SettingsItem>()
        val playerSettingsPresenter = PlayerSettingsPresenterEntryPoint.from(context)
        items.add(
            SettingsItem(
                context.getString(R.string.player_ui_hide_behavior),
                Runnable { playerSettingsPresenter.showUIAutoHide() },
                R.drawable.settings_auto_hide_ui
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendUIAutoHideRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_button_options),
                Runnable { playerSettingsPresenter.showButtons() },
                R.drawable.settings_player_buttons
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendButtonsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_show_options),
                Runnable { playerSettingsPresenter.showShows() },
                R.drawable.settings_show
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendShowsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_places),
                Runnable { playerSettingsPresenter.showPlaces() },
                R.drawable.settings_place_left
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendPlacesRows(rows) })
                .setDescription(context.getString(R.string.card_desc_places))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_seek_options),
                Runnable { playerSettingsPresenter.showSeeks() },
                R.drawable.settings_seek
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendSeeksRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_misc_options),
                Runnable { playerSettingsPresenter.showMisc() },
                R.drawable.settings_misc
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendMiscRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.player_network_stack),
                Runnable { playerSettingsPresenter.showNetworkEngine() },
                R.drawable.settings_network_engine
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendNetworkEngineRows(rows) })
                .setDescription(context.getString(R.string.card_desc_network_engine))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.client_order),
                Runnable { playerSettingsPresenter.showClientOrder() },
                R.drawable.settings_client_order
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendClientOrderRows(rows) })
                .setDescription(context.getString(R.string.card_desc_client_order))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.player_pixel_ratio),
                Runnable { playerSettingsPresenter.showPixelRatio() },
                R.drawable.settings_pixel_ratio
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendPixelRatioRows(rows) })
                .setDescription(context.getString(R.string.card_desc_pixel_ratio))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.action_repeat_mode),
                Runnable { playerSettingsPresenter.showPlaybackMode() },
                R.drawable.settings_playback_mode
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendPlaybackModeRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.music_autoplay),
                Runnable { playerSettingsPresenter.showMusicAutoplay() },
                R.drawable.settings_music_autoplay
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendMusicAutoplayRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_time_options),
                Runnable { playerSettingsPresenter.showTime() },
                R.drawable.settings_time
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendTimeRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.player_tweaks),
                Runnable { playerSettingsPresenter.showDeveloper() },
                R.drawable.settings_developer
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendDeveloperRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_disable_options),
                Runnable { playerSettingsPresenter.showDisables() },
                R.drawable.settings_disable
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendDisablesRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_unlock_options),
                Runnable { playerSettingsPresenter.showUnlocks() },
                R.drawable.settings_unlock
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendUnlocksRows(rows) })
                .setDescription(context.getString(R.string.card_desc_unlock))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_frame_options),
                Runnable { playerSettingsPresenter.showFrameDrops() },
                R.drawable.settings_frame
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendFrameDropsRows(rows) })
                .setDescription(context.getString(R.string.card_desc_frame))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_fix_options),
                Runnable { playerSettingsPresenter.showFixes() },
                R.drawable.settings_fix
            ).setPanel(settingsPanel { rows -> playerSettingsPresenter.appendFixesRows(rows) })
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
