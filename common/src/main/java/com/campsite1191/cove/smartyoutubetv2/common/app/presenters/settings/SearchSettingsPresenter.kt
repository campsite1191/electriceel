package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings

import android.content.Context
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsPanel
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.ATVBridgePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.AmazonBridgePresenter
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.SearchData

class SearchSettingsPresenter(context: Context) : BasePresenter<Void>(context) {
    private val mSearchData: SearchData = SearchData.instance(context)

    /**
     * The General card of the Search settings (was Misc). The disables were the Disables card.
     */
    fun showGeneral() {
        AppDialogPresenter.instance(context).showPanel(
            context!!.getString(R.string.settings_general),
            object : SettingsPanel {
                override fun appendRows(rows: SettingsRows) {
                    this@SearchSettingsPresenter.appendGeneralRows(rows)
                }
            },
            Runnable {
                if (mSearchData.isSearchHistoryDisabled()) {
                    MediaServiceManager.instance().clearSearchHistory()
                }
            }
        )
    }

    /**
     * The rows of the panel showGeneral shows (see SettingsPanel)
     */
    fun appendGeneralRows(rows: SettingsRows) {
        val options = mutableListOf<OptionItem>()

        //options.add(UiOptionItem.from(getContext().getString(R.string.disable_popular_searches),
        //        option -> mSearchData.disablePopularSearches(option.isSelected()),
        //        mSearchData.isPopularSearchesDisabled()));

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.search_background_playback),
                { option -> mSearchData.setTempBackgroundModeEnabled(option.isSelected()) },
                mSearchData.isTempBackgroundModeEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.instant_voice_search),
                { option -> mSearchData.setInstantVoiceSearchEnabled(option.isSelected()) },
                mSearchData.isInstantVoiceSearchEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.focus_on_search_results),
                { option -> mSearchData.setFocusOnResultsEnabled(option.isSelected()) },
                mSearchData.isFocusOnResultsEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.keyboard_auto_show),
                { option -> mSearchData.setKeyboardAutoShowEnabled(option.isSelected()) },
                mSearchData.isKeyboardAutoShowEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.keyboard_fix),
                { option -> mSearchData.setKeyboardFixEnabled(option.isSelected()) },
                mSearchData.isKeyboardFixEnabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.typing_corrections),
                { option -> mSearchData.setTypingCorrectionDisabled(option.isSelected()) },
                mSearchData.isTypingCorrectionDisabled()
            )
        )

        options.add(
            UiOptionItem.from(
                context!!.getString(R.string.disable_search_history),
                { option -> mSearchData.setSearchHistoryDisabled(option.isSelected()) },
                mSearchData.isSearchHistoryDisabled()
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

        val atvPresenter: ATVBridgePresenter = ATVBridgePresenter.instance(context!!)
        atvPresenter.runBridgeInstaller(true)
        atvPresenter.unhold()

        val amazonPresenter: AmazonBridgePresenter = AmazonBridgePresenter.instance(context!!)
        amazonPresenter.runBridgeInstaller(true)
        amazonPresenter.unhold()
    }

    /**
     * The Voice engine card of the Search settings
     */
    fun showVoiceEngine() {
        AppDialogPresenter.instance(context).showPanel(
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
                    { mSearchData.setSpeechRecognizerType(pair[1]) },
                    mSearchData.getSpeechRecognizerType() == pair[1]
                )
            )
        }

        val title = context!!.getString(R.string.settings_voice_engine)
        settingsPresenter.appendRadioCategory(title, options)
    }

    companion object {
        @JvmStatic
        fun instance(context: Context): SearchSettingsPresenter = SearchSettingsPresenter(context)
    }
}
