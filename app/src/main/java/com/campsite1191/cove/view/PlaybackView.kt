package com.campsite1191.cove.view

import com.campsite1191.cove.playback.models.manager.PlayerManager

interface PlaybackView : PlayerManager {
    override fun showProgressBar(show: Boolean)
}
