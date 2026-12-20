package com.liskovsoft.smartyoutubetv2.tv.ui.modern.playback;

import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerButtons;
import com.liskovsoft.smartyoutubetv2.tv.R;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;

public class ModernActionStyleTest {
    @Test
    public void groups_followReferenceLayout() {
        assertEquals(ModernActionStyle.GROUP_LEFT, ModernActionStyle.groupOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_channel, false));
        assertEquals(ModernActionStyle.GROUP_LEFT, ModernActionStyle.groupOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_info, false));
        assertEquals(ModernActionStyle.GROUP_SOCIAL, ModernActionStyle.groupOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_thumbs_up, false));
        assertEquals(ModernActionStyle.GROUP_SOCIAL, ModernActionStyle.groupOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_chat, false));
        assertEquals(ModernActionStyle.GROUP_OTHER, ModernActionStyle.groupOf(androidx.leanback.R.id.lb_control_high_quality, false));
        assertEquals(ModernActionStyle.GROUP_OTHER, ModernActionStyle.groupOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_video_speed, false));
        assertEquals(ModernActionStyle.GROUP_TRANSPORT, ModernActionStyle.groupOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_video_speed, true));
    }

    @Test
    public void shapes() {
        assertEquals(ModernActionStyle.SHAPE_AVATAR, ModernActionStyle.shapeOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_channel));
        // The video description is the "i" icon (final layout of the player)
        assertEquals(ModernActionStyle.SHAPE_ICON, ModernActionStyle.shapeOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_info));
        assertEquals(R.drawable.modern_ic_info, ModernActionStyle.iconOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_info, false));
        assertEquals(ModernActionStyle.SHAPE_ICON, ModernActionStyle.shapeOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_subscribe));
        assertEquals(ModernActionStyle.SHAPE_ICON, ModernActionStyle.shapeOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_thumbs_up));
    }

    @Test
    public void icons_dependOnState() {
        assertEquals(R.drawable.modern_ic_thumb_up, ModernActionStyle.iconOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_thumbs_up, false));
        assertEquals(R.drawable.modern_ic_thumb_up_filled, ModernActionStyle.iconOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_thumbs_up, true));
        assertEquals(R.drawable.modern_ic_high_quality, ModernActionStyle.iconOf(androidx.leanback.R.id.lb_control_high_quality, false));
        assertEquals(R.drawable.modern_ic_high_quality, ModernActionStyle.iconOf(androidx.leanback.R.id.lb_control_high_quality, true));
        assertEquals(R.drawable.modern_ic_closed_caption, ModernActionStyle.iconOf(androidx.leanback.R.id.lb_control_closed_captioning, false));
        assertEquals(R.drawable.modern_ic_closed_caption, ModernActionStyle.iconOf(androidx.leanback.R.id.lb_control_closed_captioning, true));
        assertEquals(0, ModernActionStyle.iconOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_channel, false));
        assertEquals(R.drawable.modern_ic_notifications, ModernActionStyle.iconOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_subscribe, false));
        assertEquals(R.drawable.modern_ic_notifications_filled, ModernActionStyle.iconOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_subscribe, true));
    }

    @Test
    public void startGroup_avatarDescriptionSubscription() {
        int avatar = startOrder(com.liskovsoft.smartyoutubetv2.common.R.id.action_channel);
        int description = startOrder(com.liskovsoft.smartyoutubetv2.common.R.id.action_info);
        int subscription = startOrder(com.liskovsoft.smartyoutubetv2.common.R.id.action_subscribe);
        org.junit.Assert.assertTrue(avatar < description && description < subscription);
    }

    /**
     * The time codes of the description: next to the description, a table of contents icon
     */
    @Test
    public void timestamps_nextToTheDescription() {
        assertEquals(ModernActionStyle.GROUP_LEFT, ModernActionStyle.groupOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_timestamps, false));
        assertEquals(R.drawable.modern_ic_timestamps, ModernActionStyle.iconOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_timestamps, false));
        assertEquals(R.drawable.modern_ic_timestamps_filled, ModernActionStyle.iconOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_timestamps, true));
        assertEquals(startOrder(com.liskovsoft.smartyoutubetv2.common.R.id.action_info) + 1, startOrder(com.liskovsoft.smartyoutubetv2.common.R.id.action_timestamps));
        assertEquals(startOrder(com.liskovsoft.smartyoutubetv2.common.R.id.action_timestamps) + 1, startOrder(com.liskovsoft.smartyoutubetv2.common.R.id.action_video_links));
    }

    /**
     * The links of the description to other videos: after the timestamps, before the subscription, a stack of videos icon
     */
    @Test
    public void videoLinks_afterTheTimestamps() {
        assertEquals(ModernActionStyle.GROUP_LEFT, ModernActionStyle.groupOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_video_links, false));
        assertEquals(R.drawable.modern_ic_video_links, ModernActionStyle.iconOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_video_links, false));
        assertEquals(R.drawable.modern_ic_video_links_filled, ModernActionStyle.iconOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_video_links, true));
        assertEquals(startOrder(com.liskovsoft.smartyoutubetv2.common.R.id.action_timestamps) + 1, startOrder(com.liskovsoft.smartyoutubetv2.common.R.id.action_video_links));
        assertEquals(startOrder(com.liskovsoft.smartyoutubetv2.common.R.id.action_video_links) + 1, startOrder(com.liskovsoft.smartyoutubetv2.common.R.id.action_subscribe));
    }

    /**
     * The button of the top right corner clocks: on the right, in the end pill, a clock filled while it hides them
     */
    @Test
    public void clocks_onTheRight() {
        assertEquals(ModernActionStyle.GROUP_OTHER, ModernActionStyle.groupOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_clocks, false));
        assertEquals(R.drawable.modern_ic_schedule, ModernActionStyle.iconOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_clocks, false));
        assertEquals(R.drawable.modern_ic_schedule_filled, ModernActionStyle.iconOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_clocks, true));
    }

    /**
     * Audio only: on the right, in the end pill, headphones filled while the video is off
     */
    @Test
    public void audioOnly_onTheRight() {
        assertEquals(ModernActionStyle.GROUP_OTHER, ModernActionStyle.groupOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_audio_only, false));
        assertEquals(R.drawable.modern_ic_headphones, ModernActionStyle.iconOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_audio_only, false));
        assertEquals(R.drawable.modern_ic_headphones_filled, ModernActionStyle.iconOf(com.liskovsoft.smartyoutubetv2.common.R.id.action_audio_only, true));
    }

    /**
     * The place of an action in the start pill by default: its place in the modern player's left row, the order the settings
     * start from (PlayerButtons, #164)
     */
    private static int startOrder(int actionId) {
        List<Long> buttons = PlayerButtons.getRows(PlayerButtons.PLAYER_MODERN).get(PlayerButtons.MODERN_LEFT).buttons;

        for (int i = 0; i < buttons.size(); i++) {
            if (PlayerButtons.getActionId(buttons.get(i)) == actionId) {
                return i;
            }
        }

        return buttons.size();
    }
}
