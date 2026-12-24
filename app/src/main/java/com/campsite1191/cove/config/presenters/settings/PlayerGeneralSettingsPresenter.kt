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
    private val mPlayerSettingsPresenter: PlayerSettingsPresenter,
    private val mSettingsCardsPresenter: SettingsCardsPresenter
) : BasePresenter<Void>(context),
    SettingsCardsPresenter.Cards {

    fun show() {
        mSettingsCardsPresenter.show(this)
    }

    override fun getTitle(context: Context): String = context.getString(R.string.settings_general)

    override fun getItems(context: Context): List<SettingsItem> {
        // The caller's context localizes the rows and the panels they open (see BasePresenter.context)
        mPlayerSettingsPresenter.context = context
        val items = mutableListOf<SettingsItem>()
        items.add(
            SettingsItem(
                context.getString(R.string.player_ui_hide_behavior),
                Runnable { mPlayerSettingsPresenter.showUIAutoHide() },
                R.drawable.settings_auto_hide_ui
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendUIAutoHideRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_button_options),
                Runnable { mPlayerSettingsPresenter.showButtons() },
                R.drawable.settings_player_buttons
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendButtonsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_show_options),
                Runnable { mPlayerSettingsPresenter.showShows() },
                R.drawable.settings_show
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendShowsRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_places),
                Runnable { mPlayerSettingsPresenter.showPlaces() },
                R.drawable.settings_place_left
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendPlacesRows(rows) })
                .withDescription(context.getString(R.string.card_desc_places))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_seek_options),
                Runnable { mPlayerSettingsPresenter.showSeeks() },
                R.drawable.settings_seek
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendSeeksRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_misc_options),
                Runnable { mPlayerSettingsPresenter.showMisc() },
                R.drawable.settings_misc
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendMiscRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.player_network_stack),
                Runnable { mPlayerSettingsPresenter.showNetworkEngine() },
                R.drawable.settings_network_engine
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendNetworkEngineRows(rows) })
                .withDescription(context.getString(R.string.card_desc_network_engine))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.client_order),
                Runnable { mPlayerSettingsPresenter.showClientOrder() },
                R.drawable.settings_client_order
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendClientOrderRows(rows) })
                .withDescription(context.getString(R.string.card_desc_client_order))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.player_pixel_ratio),
                Runnable { mPlayerSettingsPresenter.showPixelRatio() },
                R.drawable.settings_pixel_ratio
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendPixelRatioRows(rows) })
                .withDescription(context.getString(R.string.card_desc_pixel_ratio))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.action_repeat_mode),
                Runnable { mPlayerSettingsPresenter.showPlaybackMode() },
                R.drawable.settings_playback_mode
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendPlaybackModeRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.music_autoplay),
                Runnable { mPlayerSettingsPresenter.showMusicAutoplay() },
                R.drawable.settings_music_autoplay
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendMusicAutoplayRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_time_options),
                Runnable { mPlayerSettingsPresenter.showTime() },
                R.drawable.settings_time
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendTimeRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.player_tweaks),
                Runnable { mPlayerSettingsPresenter.showDeveloper() },
                R.drawable.settings_developer
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendDeveloperRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_disable_options),
                Runnable { mPlayerSettingsPresenter.showDisables() },
                R.drawable.settings_disable
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendDisablesRows(rows) })
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_unlock_options),
                Runnable { mPlayerSettingsPresenter.showUnlocks() },
                R.drawable.settings_unlock
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendUnlocksRows(rows) })
                .withDescription(context.getString(R.string.card_desc_unlock))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_frame_options),
                Runnable { mPlayerSettingsPresenter.showFrameDrops() },
                R.drawable.settings_frame
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendFrameDropsRows(rows) })
                .withDescription(context.getString(R.string.card_desc_frame))
        )
        items.add(
            SettingsItem(
                context.getString(R.string.settings_fix_options),
                Runnable { mPlayerSettingsPresenter.showFixes() },
                R.drawable.settings_fix
            ).withPanel(settingsPanel { rows -> mPlayerSettingsPresenter.appendFixesRows(rows) })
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
