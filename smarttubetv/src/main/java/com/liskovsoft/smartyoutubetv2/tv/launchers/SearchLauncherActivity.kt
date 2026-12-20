package com.liskovsoft.smartyoutubetv2.tv.launchers

import android.os.Bundle
import com.liskovsoft.smartyoutubetv2.common.misc.MotherActivity
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter

class SearchLauncherActivity : MotherActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        SearchPresenter.instance(this).startSearch(null)

        finish()
    }
}
