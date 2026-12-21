package com.campsite1191.cove.browse.launchers

import android.os.Bundle
import com.campsite1191.cove.manager.MotherActivity
import com.campsite1191.cove.presenter.SearchPresenter

class SearchLauncherActivity : MotherActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        SearchPresenter.instance(this).startSearch(null)

        finish()
    }
}
