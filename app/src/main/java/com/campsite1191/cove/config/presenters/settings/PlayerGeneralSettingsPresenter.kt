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
 * The General card of the Player settings: the cards of the player settings on their own screen (Player - General).
 * It was the Options card, the general settings panel was broken up into it.
 */
@Singleton
class PlayerGeneralSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    private val playerSettingsPresenter: PlayerSettingsPresenter,
    private val settingsCardsPresenter: SettingsCardsPresenter
) : BasePresenter<Void>(context),
    SettingsCardsPresenter.Cards {

    fun show() {
        settingsCardsPresenter.show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_general)

    override fun getItems(context: Context): List<SettingsItem> {
        // The caller's context localizes the rows and the panels they open (see BasePresenter.context)
        playerSettingsPresenter.context = context
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.player_ui_hide_behavior),
                Runnable { playerSettingsPresenter.showUIAutoHide() },
                R.drawable.settings_auto_hide_ui
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendUIAutoHideRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_button_options),
                Runnable { playerSettingsPresenter.showButtons() },
                R.drawable.settings_player_buttons
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendButtonsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_show_options),
                Runnable { playerSettingsPresenter.showShows() },
                R.drawable.settings_show
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendShowsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_places),
                Runnable { playerSettingsPresenter.showPlaces() },
                R.drawable.settings_place_left
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendPlacesRows(rows) })
                .withDescription(context.getString(R.string.card_desc_places))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_seek_options),
                Runnable { playerSettingsPresenter.showSeeks() },
                R.drawable.settings_seek
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendSeeksRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_misc_options),
                Runnable { playerSettingsPresenter.showMisc() },
                R.drawable.settings_misc
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendMiscRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.player_network_stack),
                Runnable { playerSettingsPresenter.showNetworkEngine() },
                R.drawable.settings_network_engine
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendNetworkEngineRows(rows) })
                .withDescription(context.getString(R.string.card_desc_network_engine))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.client_order),
                Runnable { playerSettingsPresenter.showClientOrder() },
                R.drawable.settings_client_order
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendClientOrderRows(rows) })
                .withDescription(context.getString(R.string.card_desc_client_order))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.player_pixel_ratio),
                Runnable { playerSettingsPresenter.showPixelRatio() },
                R.drawable.settings_pixel_ratio
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendPixelRatioRows(rows) })
                .withDescription(context.getString(R.string.card_desc_pixel_ratio))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.action_repeat_mode),
                Runnable { playerSettingsPresenter.showPlaybackMode() },
                R.drawable.settings_playback_mode
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendPlaybackModeRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.music_autoplay),
                Runnable { playerSettingsPresenter.showMusicAutoplay() },
                R.drawable.settings_music_autoplay
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendMusicAutoplayRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_time_options),
                Runnable { playerSettingsPresenter.showTime() },
                R.drawable.settings_time
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendTimeRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.player_tweaks),
                Runnable { playerSettingsPresenter.showDeveloper() },
                R.drawable.settings_developer
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendDeveloperRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_disable_options),
                Runnable { playerSettingsPresenter.showDisables() },
                R.drawable.settings_disable
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendDisablesRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_unlock_options),
                Runnable { playerSettingsPresenter.showUnlocks() },
                R.drawable.settings_unlock
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendUnlocksRows(rows) })
                .withDescription(context.getString(R.string.card_desc_unlock))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_frame_options),
                Runnable { playerSettingsPresenter.showFrameDrops() },
                R.drawable.settings_frame
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendFrameDropsRows(rows) })
                .withDescription(context.getString(R.string.card_desc_frame))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_fix_options),
                Runnable { playerSettingsPresenter.showFixes() },
                R.drawable.settings_fix
            ).withPanel(settingsPanel { rows -> playerSettingsPresenter.appendFixesRows(rows) })
                .withDescription(context.getString(R.string.card_desc_fix))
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
