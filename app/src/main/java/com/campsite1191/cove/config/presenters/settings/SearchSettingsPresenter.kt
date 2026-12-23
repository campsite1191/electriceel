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
    private val mSearchData: SearchData,
    private val mDialogPresenter: AppDialogPresenter,
    private val mAtvBridgePresenter: ATVBridgePresenter,
    private val mAmazonBridgePresenter: AmazonBridgePresenter,
    private val mMediaServiceManager: MediaServiceManager,
) : BasePresenter<Void>(context) {

    /**
     * The General card of the Search settings (was Misc). The disables were the Disables card.
     */
    fun showGeneral() {
        mDialogPresenter.also { it.context = context }.showPanel(
            context!!.getString(R.string.settings_general),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@SearchSettingsPresenter.appendGeneralRows(rows)
                }
            },
            Runnable {
                if (mSearchData.isSearchHistoryDisabled) {
                    mMediaServiceManager.clearSearchHistory()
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
        //        option -> mSearchData.disablePopularSearches(option.isSelected()),
        //        mSearchData.isPopularSearchesDisabled));

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.search_background_playback),
                { option -> mSearchData.isTempBackgroundModeEnabled = option.isSelected() },
                mSearchData.isTempBackgroundModeEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.instant_voice_search),
                { option -> mSearchData.isInstantVoiceSearchEnabled = option.isSelected() },
                mSearchData.isInstantVoiceSearchEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.focus_on_search_results),
                { option -> mSearchData.isFocusOnResultsEnabled = option.isSelected() },
                mSearchData.isFocusOnResultsEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.keyboard_auto_show),
                { option -> mSearchData.isKeyboardAutoShowEnabled = option.isSelected() },
                mSearchData.isKeyboardAutoShowEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.keyboard_fix),
                { option -> mSearchData.isKeyboardFixEnabled = option.isSelected() },
                mSearchData.isKeyboardFixEnabled
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.typing_corrections),
                { option -> mSearchData.isTypingCorrectionDisabled = option.isSelected() },
                mSearchData.isTypingCorrectionDisabled
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.disable_search_history),
                { option -> mSearchData.isSearchHistoryDisabled = option.isSelected() },
                mSearchData.isSearchHistoryDisabled
            )
        )

        // Was in About
        val globalSearch: OptionItem = UiOptionItem.from(
            context!!.getString(R.string.enable_voice_search)
        ) { startBridgePresenter() }
        globalSearch.setMenu(true)
        options.add(globalSearch)

        rows.appendToggleCategory(context!!.getString(R.string.settings_general), options)
    }

    private fun startBridgePresenter() {
        MessageHelpers.showLongMessage(context, R.string.enable_voice_search_desc)

        mAtvBridgePresenter.also { it.context = context }.runBridgeInstaller(true)

        mAmazonBridgePresenter.also { it.context = context }.runBridgeInstaller(true)
    }

    /**
     * The Voice engine card of the Search settings
     */
    fun showVoiceEngine() {
        mDialogPresenter.also { it.context = context }.showPanel(
            context!!.getString(R.string.settings_voice_engine),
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
                    context!!.getString(pair[0]),
                    { mSearchData.speechRecognizerType = pair[1] },
                    mSearchData.speechRecognizerType == pair[1]
                )
            )
        }

        val title = context!!.getString(R.string.settings_voice_engine)
        settingsPresenter.appendRadioCategory(title, options)
    }
}
