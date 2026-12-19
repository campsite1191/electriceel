package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions;

import android.content.Context;
import com.liskovsoft.smartyoutubetv2.tv.R;

public class VideoSpeedAction extends TwoStateAction {
    public VideoSpeedAction(Context context) {
        super(context, com.liskovsoft.smartyoutubetv2.common.R.id.action_video_speed, com.liskovsoft.smartyoutubetv2.common.R.drawable.action_video_speed);

        String[] labels = new String[2];
        // Note, labels denote the action taken when clicked
        labels[INDEX_OFF] = context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.action_video_speed);
        labels[INDEX_ON] = context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.action_video_speed);
        setLabels(labels);
    }
}
