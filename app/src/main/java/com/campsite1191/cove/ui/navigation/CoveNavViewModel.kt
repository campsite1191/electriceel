package com.campsite1191.cove.ui.navigation

import androidx.lifecycle.ViewModel
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.BrowsePresenter
import com.campsite1191.cove.presenter.ChannelPresenter
import com.campsite1191.cove.presenter.ChannelUploadsPresenter
import com.campsite1191.cove.presenter.KeywordWordsPresenter
import com.campsite1191.cove.presenter.SearchPresenter
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import com.campsite1191.cove.presenter.SignInPresenter
import com.campsite1191.cove.presenter.WebBrowserPresenter
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class CoveNavViewModel @Inject constructor(
    val settingsCardsPresenter: SettingsCardsPresenter,
    val searchPresenter: SearchPresenter,
    val channelPresenter: ChannelPresenter,
    val channelUploadsPresenter: ChannelUploadsPresenter,
    val signInPresenter: SignInPresenter,
    val keywordWordsPresenter: KeywordWordsPresenter,
    val webBrowserPresenter: WebBrowserPresenter,
    val browsePresenter: BrowsePresenter,
    val appDialogPresenter: AppDialogPresenter
) : ViewModel()
