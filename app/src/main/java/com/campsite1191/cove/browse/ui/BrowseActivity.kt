package com.campsite1191.cove.browse.ui

import android.os.Bundle
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.presenter.BrowsePresenter
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.common.LeanbackActivity
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class BrowseActivity : LeanbackActivity() {
    @Inject lateinit var browsePresenter: BrowsePresenter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setContentView(R.layout.fragment_main)
        } catch (e: NoClassDefFoundError) {
            // Failed resolution of: Landroidx/lifecycle/ViewTreeLifecycleOwner;
            MessageHelpers.showMessage(this, e.message)
        }
    }

    override fun initTheme() {
        val browseThemeResId = MainUIData.instance(this).colorScheme.browseThemeResId
        if (browseThemeResId > 0) {
            setTheme(browseThemeResId)
        }
    }

    override fun onBackPressed() {
        // The results of a search of History or Subscriptions close first, wherever the focus is (see BrowsePresenter.onBack)
        if (browsePresenter.onBack()) {
            return
        }

        super.onBackPressed()
    }
}
