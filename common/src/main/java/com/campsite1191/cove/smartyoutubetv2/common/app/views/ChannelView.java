package com.campsite1191.cove.smartyoutubetv2.common.app.views;

import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup;

public interface ChannelView {
    void update(VideoGroup videoGroup);
    void setPosition(int index);
    void showProgressBar(boolean show);
    void clear();
}
