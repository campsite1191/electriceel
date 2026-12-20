package com.liskovsoft.smartyoutubetv2.tv.launchers

import android.os.Bundle
import com.liskovsoft.smartyoutubetv2.common.misc.MotherActivity
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter

class SubscriptionsLauncherActivity : MotherActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        BrowsePresenter.instance(this).selectSection(MediaGroup.TYPE_SUBSCRIPTIONS)

        finish()
    }
}
