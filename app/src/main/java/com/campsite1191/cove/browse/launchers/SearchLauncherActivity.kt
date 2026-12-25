package com.campsite1191.cove.browse.launchers

import android.os.Bundle
import com.campsite1191.cove.manager.MotherActivity
import com.campsite1191.cove.presenter.SearchPresenter
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SearchLauncherActivity : MotherActivity() {
    @JvmField @Inject var searchPresenterBacking: SearchPresenter? = null
    private val searchPresenter: SearchPresenter get() = requireNotNull(searchPresenterBacking)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        searchPresenter.startSearch(null)

        finish()
    }
}
