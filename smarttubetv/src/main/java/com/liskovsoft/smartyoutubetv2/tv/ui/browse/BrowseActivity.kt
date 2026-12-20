package com.liskovsoft.smartyoutubetv2.tv.ui.browse

import android.os.Bundle
import com.liskovsoft.sharedutils.helpers.MessageHelpers
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity

class BrowseActivity : LeanbackActivity() {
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
        if (BrowsePresenter.instance(this).onBack()) {
            return
        }

        super.onBackPressed()
    }
}
