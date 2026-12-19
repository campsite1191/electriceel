package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions;

import android.content.Context;

import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * Whether the top right corner clocks (the clock and the ending time) show and hide with the controls, for the video playing. On:
 * they auto-hide.
 */
public class ClocksAction extends TwoStateAction {
    public ClocksAction(Context context) {
        // Nothing on a long press
        super(context, com.liskovsoft.smartyoutubetv2.common.R.id.action_clocks, com.liskovsoft.smartyoutubetv2.common.R.drawable.action_clocks, false);

        String[] labels = new String[2];
        // Note, labels denote the action taken when clicked
        labels[INDEX_OFF] = context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.action_auto_hide_clocks);
        labels[INDEX_ON] = context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.action_always_show_clocks);
        setLabels(labels);
    }
}
