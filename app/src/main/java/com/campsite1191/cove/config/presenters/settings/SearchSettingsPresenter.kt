package com.campsite1191.cove.config.presenters.settings

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.SearchData
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.model.SettingsRows
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.presenter.dialogs.ATVBridgePresenter
import com.campsite1191.cove.presenter.dialogs.AmazonBridgePresenter
import com.campsite1191.cove.util.helpers.MessageHelpers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SearchSettingsPresenter @Inject constructor(
    @ApplicationContext context: Context,
    override val searchData: SearchData,
    private val dialogPresenter: AppDialogPresenter,
    private val atvBridgePresenter: ATVBridgePresenter,
    private val amazonBridgePresenter: AmazonBridgePresenter,
    private val mediaServiceManager: MediaServiceManager
) : BasePresenter<Void>(context) {

    /**
     * The General card of the Search settings (was Misc). The disables were the Disables card.
     */
    fun showGeneral() {
        dialogPresenter.also { it.context = context }.showPanel(
            requireNotNull(context).getString(R.string.settings_general),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@SearchSettingsPresenter.appendGeneralRows(rows)
                }
            },
            {
                if (searchData.isSearchHistoryDisabled) {
                    mediaServiceManager.clearSearchHistory()
                }
            }
        )
    }

    /**
     * The rows of the panel showGeneral shows (see SettingsPanel)
     */
    fun appendGeneralRows(rows: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        // options.add(UiOptionItem.from(getContext().getString(R.string.disable_popular_searches),
        //        option -> searchData.disablePopularSearches(option.isSelected()),
        //        searchData.isPopularSearchesDisabled));

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.search_background_playback),
                { option -> searchData.isTempBackgroundModeEnabled = option.isSelected() },
                searchData.isTempBackgroundModeEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.instant_voice_search),
                { option -> searchData.isInstantVoiceSearchEnabled = option.isSelected() },
                searchData.isInstantVoiceSearchEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.focus_on_search_results),
                { option -> searchData.isFocusOnResultsEnabled = option.isSelected() },
                searchData.isFocusOnResultsEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.keyboard_auto_show),
                { option -> searchData.isKeyboardAutoShowEnabled = option.isSelected() },
                searchData.isKeyboardAutoShowEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.keyboard_fix),
                { option -> searchData.isKeyboardFixEnabled = option.isSelected() },
                searchData.isKeyboardFixEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.typing_corrections),
                { option -> searchData.isTypingCorrectionDisabled = option.isSelected() },
                searchData.isTypingCorrectionDisabled
            )
        )

        options.add(
            UiOptionItem.from(
                requireNotNull(context).getString(R.string.disable_search_history),
                { option -> searchData.isSearchHistoryDisabled = option.isSelected() },
                searchData.isSearchHistoryDisabled
            )
        )

        // Was in About
        val globalSearch: OptionItem = UiOptionItem.from(
            requireNotNull(context).getString(R.string.enable_voice_search)
        ) { startBridgePresenter() }
        globalSearch.updateMenu(true)
        options.add(globalSearch)

        rows.appendToggleCategory(requireNotNull(context).getString(R.string.settings_general), options)
    }

    private fun startBridgePresenter() {
        MessageHelpers.showLongMessage(context, R.string.enable_voice_search_desc)

        atvBridgePresenter.also { it.context = context }.runBridgeInstaller(true)

        amazonBridgePresenter.also { it.context = context }.runBridgeInstaller(true)
    }

    /**
     * The Voice engine card of the Search settings
     */
    fun showVoiceEngine() {
        dialogPresenter.also { it.context = context }.showPanel(
            requireNotNull(context).getString(R.string.settings_voice_engine),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@SearchSettingsPresenter.appendVoiceEngineRows(rows)
                }
            },
            null
        )
    }

    /**
     * The rows of the panel showVoiceEngine shows (see SettingsPanel)
     */
    fun appendVoiceEngineRows(settingsPresenter: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        for (pair in arrayOf(
            intArrayOf(R.string.speech_recognizer_system, SearchData.SPEECH_RECOGNIZER_SYSTEM),
            intArrayOf(R.string.speech_recognizer_external_1, SearchData.SPEECH_RECOGNIZER_INTENT),
            intArrayOf(R.string.speech_recognizer_external_2, SearchData.SPEECH_RECOGNIZER_GOTEV)
        )) {
            options.add(
                UiOptionItem.from(
                    requireNotNull(context).getString(pair[0]),
                    { searchData.speechRecognizerType = pair[1] },
                    searchData.speechRecognizerType == pair[1]
                )
            )
        }

        val title = requireNotNull(context).getString(R.string.settings_voice_engine)
        settingsPresenter.appendRadioCategory(title, options)
    }
}
