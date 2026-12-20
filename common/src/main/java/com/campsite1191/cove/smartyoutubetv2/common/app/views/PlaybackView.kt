package com.campsite1191.cove.smartyoutubetv2.common.app.views

import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager.PlayerManager

interface PlaybackView : PlayerManager {
    override fun showProgressBar(show: Boolean)
}
