package com.campsite1191.cove.ui.modern.playback

import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerButtons
import com.campsite1191.cove.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModernActionStyleTest {
    @Test
    fun groups_followReferenceLayout() {
        assertEquals(ModernActionStyle.GROUP_LEFT, ModernActionStyle.groupOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_channel, false))
        assertEquals(ModernActionStyle.GROUP_LEFT, ModernActionStyle.groupOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_info, false))
        assertEquals(ModernActionStyle.GROUP_SOCIAL, ModernActionStyle.groupOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_thumbs_up, false))
        assertEquals(ModernActionStyle.GROUP_SOCIAL, ModernActionStyle.groupOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_chat, false))
        assertEquals(ModernActionStyle.GROUP_OTHER, ModernActionStyle.groupOf(androidx.leanback.R.id.lb_control_high_quality, false))
        assertEquals(ModernActionStyle.GROUP_OTHER, ModernActionStyle.groupOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_video_speed, false))
        assertEquals(ModernActionStyle.GROUP_TRANSPORT, ModernActionStyle.groupOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_video_speed, true))
    }

    @Test
    fun shapes() {
        assertEquals(ModernActionStyle.SHAPE_AVATAR, ModernActionStyle.shapeOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_channel))
        // The video description is the "i" icon (final layout of the player)
        assertEquals(ModernActionStyle.SHAPE_ICON, ModernActionStyle.shapeOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_info))
        assertEquals(R.drawable.modern_ic_info, ModernActionStyle.iconOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_info, false))
        assertEquals(ModernActionStyle.SHAPE_ICON, ModernActionStyle.shapeOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_subscribe))
        assertEquals(ModernActionStyle.SHAPE_ICON, ModernActionStyle.shapeOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_thumbs_up))
    }

    @Test
    fun icons_dependOnState() {
        assertEquals(R.drawable.modern_ic_thumb_up, ModernActionStyle.iconOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_thumbs_up, false))
        assertEquals(R.drawable.modern_ic_thumb_up_filled, ModernActionStyle.iconOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_thumbs_up, true))
        assertEquals(R.drawable.modern_ic_high_quality, ModernActionStyle.iconOf(androidx.leanback.R.id.lb_control_high_quality, false))
        assertEquals(R.drawable.modern_ic_high_quality, ModernActionStyle.iconOf(androidx.leanback.R.id.lb_control_high_quality, true))
        assertEquals(R.drawable.modern_ic_closed_caption, ModernActionStyle.iconOf(androidx.leanback.R.id.lb_control_closed_captioning, false))
        assertEquals(R.drawable.modern_ic_closed_caption, ModernActionStyle.iconOf(androidx.leanback.R.id.lb_control_closed_captioning, true))
        assertEquals(0, ModernActionStyle.iconOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_channel, false))
        assertEquals(R.drawable.modern_ic_notifications, ModernActionStyle.iconOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_subscribe, false))
        assertEquals(R.drawable.modern_ic_notifications_filled, ModernActionStyle.iconOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_subscribe, true))
    }

    @Test
    fun startGroup_avatarDescriptionSubscription() {
        val avatar = startOrder(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_channel)
        val description = startOrder(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_info)
        val subscription = startOrder(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_subscribe)
        assertTrue(avatar < description && description < subscription)
    }

    /**
     * The time codes of the description: next to the description, a table of contents icon
     */
    @Test
    fun timestamps_nextToTheDescription() {
        assertEquals(ModernActionStyle.GROUP_LEFT, ModernActionStyle.groupOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_timestamps, false))
        assertEquals(R.drawable.modern_ic_timestamps, ModernActionStyle.iconOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_timestamps, false))
        assertEquals(R.drawable.modern_ic_timestamps_filled, ModernActionStyle.iconOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_timestamps, true))
        assertEquals(startOrder(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_info) + 1, startOrder(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_timestamps))
        assertEquals(startOrder(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_timestamps) + 1, startOrder(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_video_links))
    }

    /**
     * The links of the description to other videos: after the timestamps, before the subscription, a stack of videos icon
     */
    @Test
    fun videoLinks_afterTheTimestamps() {
        assertEquals(ModernActionStyle.GROUP_LEFT, ModernActionStyle.groupOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_video_links, false))
        assertEquals(R.drawable.modern_ic_video_links, ModernActionStyle.iconOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_video_links, false))
        assertEquals(R.drawable.modern_ic_video_links_filled, ModernActionStyle.iconOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_video_links, true))
        assertEquals(startOrder(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_timestamps) + 1, startOrder(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_video_links))
        assertEquals(startOrder(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_video_links) + 1, startOrder(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_subscribe))
    }

    /**
     * The button of the top right corner clocks: on the right, in the end pill, a clock filled while it hides them
     */
    @Test
    fun clocks_onTheRight() {
        assertEquals(ModernActionStyle.GROUP_OTHER, ModernActionStyle.groupOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_clocks, false))
        assertEquals(R.drawable.modern_ic_schedule, ModernActionStyle.iconOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_clocks, false))
        assertEquals(R.drawable.modern_ic_schedule_filled, ModernActionStyle.iconOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_clocks, true))
    }

    /**
     * Audio only: on the right, in the end pill, headphones filled while the video is off
     */
    @Test
    fun audioOnly_onTheRight() {
        assertEquals(ModernActionStyle.GROUP_OTHER, ModernActionStyle.groupOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_audio_only, false))
        assertEquals(R.drawable.modern_ic_headphones, ModernActionStyle.iconOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_audio_only, false))
        assertEquals(R.drawable.modern_ic_headphones_filled, ModernActionStyle.iconOf(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_audio_only, true))
    }

    /**
     * The place of an action in the start pill by default: its place in the modern player's left row, the order the settings
     * start from (PlayerButtons, #164)
     */
    private fun startOrder(actionId: Int): Int {
        val buttons = PlayerButtons.getRows(PlayerButtons.PLAYER_MODERN)[PlayerButtons.MODERN_LEFT].buttons

        for (i in buttons.indices) {
            if (PlayerButtons.getActionId(buttons[i]) == actionId) {
                return i
            }
        }

        return buttons.size
    }
}
