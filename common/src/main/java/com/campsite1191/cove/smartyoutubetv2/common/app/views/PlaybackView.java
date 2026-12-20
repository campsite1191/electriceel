package com.campsite1191.cove.smartyoutubetv2.common.app.views;

import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager.PlayerManager;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.listener.PlayerEventListener;

public interface PlaybackView extends PlayerManager {
    void showProgressBar(boolean show);
}
