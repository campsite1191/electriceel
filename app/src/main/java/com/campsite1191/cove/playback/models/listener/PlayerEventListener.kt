package com.campsite1191.cove.playback.models.listener

import com.campsite1191.cove.manager.TickleManager.TickleListener
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.model.Video

interface PlayerEventListener :
    PlayerUiEventListener,
    PlayerEngineEventListener,
    ViewEventListener,
    TickleListener {
    fun onNewVideo(item: Video?)
    fun onMetadata(metadata: MediaItemMetadata?)

    /**
     * Called after creation of [com.campsite1191.cove.playback.models.manager.PlayerManager]
     */
    fun onInit()
    fun onFinish()
}
