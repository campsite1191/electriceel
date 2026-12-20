package com.liskovsoft.smartyoutubetv2.common.app.models.playback.listener

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.misc.TickleManager.TickleListener

interface PlayerEventListener : PlayerUiEventListener, PlayerEngineEventListener, ViewEventListener, TickleListener {
    fun onNewVideo(item: Video?)
    fun onMetadata(metadata: MediaItemMetadata?)

    /**
     * Called after creation of [com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerManager]
     */
    fun onInit()
    fun onFinish()
}
