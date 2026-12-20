package com.campsite1191.cove.launchers

import android.os.Bundle
import com.campsite1191.cove.smartyoutubetv2.common.misc.MotherActivity
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SearchPresenter

class SearchLauncherActivity : MotherActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        SearchPresenter.instance(this).startSearch(null)

        finish()
    }
}
