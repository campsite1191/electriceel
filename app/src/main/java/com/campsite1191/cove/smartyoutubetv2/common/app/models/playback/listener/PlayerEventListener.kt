package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.listener

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.misc.TickleManager.TickleListener

interface PlayerEventListener : PlayerUiEventListener, PlayerEngineEventListener, ViewEventListener, TickleListener {
    fun onNewVideo(item: Video?)
    fun onMetadata(metadata: MediaItemMetadata?)

    /**
     * Called after creation of [com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager.PlayerManager]
     */
    fun onInit()
    fun onFinish()
}
