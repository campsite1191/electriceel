package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions;

import android.content.Context;

import com.liskovsoft.smartyoutubetv2.tv.R;

public class SoundOffAction extends TwoStateAction {
    public SoundOffAction(Context context) {
        super(context, com.liskovsoft.smartyoutubetv2.common.R.id.action_sound_off, com.liskovsoft.smartyoutubetv2.common.R.drawable.action_sound_off);

        String label = context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.action_sound_off);
        String[] labels = new String[2];
        // Note, labels denote the action taken when clicked
        labels[INDEX_OFF] = label;
        labels[INDEX_ON] = label;
        setLabels(labels);
    }
}
