package com.campsite1191.cove.browse.launchers

import android.os.Bundle
import com.campsite1191.cove.manager.MotherActivity
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.presenter.BrowsePresenter
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SubscriptionsLauncherActivity : MotherActivity() {
    @Inject lateinit var browsePresenter: BrowsePresenter
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        browsePresenter.selectSection(MediaGroup.TYPE_SUBSCRIPTIONS)

        finish()
    }
}
