package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions;

import android.content.Context;
import android.graphics.drawable.BitmapDrawable;
import androidx.leanback.widget.Action;
import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * An action for displaying a HQ (High Quality) icon.
 */
public class HighQualityAction extends Action {
    public HighQualityAction(Context context) {
        super(androidx.leanback.R.id.lb_control_high_quality);
        BitmapDrawable uncoloredDrawable = (BitmapDrawable) ActionHelpers.getStyledDrawable(context,
                androidx.leanback.R.styleable.lbPlaybackControlsActionIcons_high_quality);

        setIcon(uncoloredDrawable);
        setLabel1(context.getString(
                com.liskovsoft.smartyoutubetv2.common.R.string.playback_settings));
    }
}
