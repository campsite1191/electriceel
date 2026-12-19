package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions;

import android.content.Context;
import com.liskovsoft.smartyoutubetv2.tv.R;

public class VideoStatsAction extends TwoStateAction {
    public VideoStatsAction(Context context) {
        super(context, com.liskovsoft.smartyoutubetv2.common.R.id.action_video_stats, com.liskovsoft.smartyoutubetv2.common.R.drawable.action_video_stats, false);

        String[] labels = new String[2];
        // Note, labels denote the action taken when clicked
        labels[INDEX_OFF] = context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.player_tweaks);
        labels[INDEX_ON] = context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.player_tweaks);
        setLabels(labels);
    }
}
