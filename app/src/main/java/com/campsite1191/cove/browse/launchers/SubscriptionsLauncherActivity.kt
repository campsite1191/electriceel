package com.campsite1191.cove.browse.launchers

import android.os.Bundle
import com.campsite1191.cove.manager.MotherActivity
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.presenter.BrowsePresenter

class SubscriptionsLauncherActivity : MotherActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        BrowsePresenter.instance(this).selectSection(MediaGroup.TYPE_SUBSCRIPTIONS)

        finish()
    }
}
