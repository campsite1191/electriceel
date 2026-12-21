package com.campsite1191.cove.launchers

import android.os.Bundle
import com.campsite1191.cove.smartyoutubetv2.common.misc.MotherActivity
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.BrowsePresenter

class ChannelsLauncherActivity : MotherActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        BrowsePresenter.instance(this).selectSection(MediaGroup.TYPE_CHANNEL_UPLOADS)

        finish()
    }
}
