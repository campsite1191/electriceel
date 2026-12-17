package com.liskovsoft.smartyoutubetv2.tv.ui.modern.playback

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerButtons
import com.liskovsoft.smartyoutubetv2.tv.R

/**
 * Placement and icons of the player actions in the modern controls row.
 */
object ModernActionStyle {
    const val GROUP_LEFT = 0
    const val GROUP_SOCIAL = 1
    const val GROUP_OTHER = 2
    const val GROUP_TRANSPORT = 3
    const val SHAPE_ICON = 0
    const val SHAPE_AVATAR = 1

    private val icons = hashMapOf<Int, IntArray>()
    private val groups = hashMapOf<Int, Int>()
    private val playbackModeIcons = hashMapOf<Int, Int>()

    init {
        val rows = PlayerButtons.getRows(PlayerButtons.PLAYER_MODERN)
        group(GROUP_LEFT, rows[PlayerButtons.MODERN_LEFT])
        group(GROUP_SOCIAL, rows[PlayerButtons.MODERN_SOCIAL])

        icon(R.id.action_info, R.drawable.modern_ic_info, R.drawable.modern_ic_info_filled)
        icon(R.id.action_subscribe, R.drawable.modern_ic_notifications, R.drawable.modern_ic_notifications_filled)
        icon(R.id.action_thumbs_up, R.drawable.modern_ic_thumb_up, R.drawable.modern_ic_thumb_up_filled)
        icon(R.id.action_thumbs_down, R.drawable.modern_ic_thumb_down, R.drawable.modern_ic_thumb_down_filled)
        icon(R.id.action_chat, R.drawable.modern_ic_chat, R.drawable.modern_ic_chat_filled)
        icon(R.id.action_playlist_add, R.drawable.modern_ic_playlist_add, R.drawable.modern_ic_playlist_add_check)
        icon(R.id.action_share, R.drawable.modern_ic_share, R.drawable.modern_ic_share_filled)
        icon(R.id.action_playback_queue, R.drawable.modern_ic_queue_music, R.drawable.modern_ic_queue_music_filled)
        icon(R.id.lb_control_closed_captioning, R.drawable.modern_ic_closed_caption, R.drawable.modern_ic_closed_caption_filled)
        icon(R.id.lb_control_high_quality, R.drawable.modern_ic_high_quality, R.drawable.modern_ic_high_quality_filled)
        icon(R.id.action_video_speed, R.drawable.modern_ic_speed, R.drawable.modern_ic_speed_filled)
        icon(R.id.action_pip, R.drawable.modern_ic_picture_in_picture, R.drawable.modern_ic_picture_in_picture_filled)
        icon(R.id.action_screen_dimming, R.drawable.modern_ic_dark_mode, R.drawable.modern_ic_dark_mode_filled)
        icon(R.id.action_search, R.drawable.modern_ic_search, R.drawable.modern_ic_search_filled)
        icon(R.id.action_seek_interval, R.drawable.modern_ic_timer, R.drawable.modern_ic_timer_filled)
        icon(R.id.action_video_zoom, R.drawable.modern_ic_aspect_ratio, R.drawable.modern_ic_aspect_ratio_filled)
        icon(R.id.action_rotate, R.drawable.modern_ic_screen_rotation, R.drawable.modern_ic_screen_rotation_filled)
        icon(R.id.action_flip, R.drawable.modern_ic_flip, R.drawable.modern_ic_flip_filled)
        icon(R.id.action_sound_off, R.drawable.modern_ic_volume_off, R.drawable.modern_ic_volume_off_filled)
        icon(R.id.action_audio_only, R.drawable.modern_ic_headphones, R.drawable.modern_ic_headphones_filled)
        icon(R.id.action_afr, R.drawable.modern_ic_hd, R.drawable.modern_ic_hd_filled)
        icon(R.id.action_content_block, R.drawable.modern_ic_sponsor_block, R.drawable.modern_ic_sponsor_block_filled)
        icon(R.id.action_video_stats, R.drawable.modern_ic_bar_chart, R.drawable.modern_ic_bar_chart_filled)
        icon(R.id.action_next_frame, R.drawable.modern_ic_next_frame, R.drawable.modern_ic_next_frame)
        icon(R.id.action_timestamps, R.drawable.modern_ic_timestamps, R.drawable.modern_ic_timestamps)
        icon(R.id.action_video_links, R.drawable.modern_ic_video_links, R.drawable.modern_ic_video_links)
        icon(R.id.action_clocks, R.drawable.modern_ic_schedule, R.drawable.modern_ic_schedule_filled)

        playbackModeIcons[PlayerConstants.PLAYBACK_MODE_CLOSE] = R.drawable.modern_ic_repeat_off
        playbackModeIcons[PlayerConstants.PLAYBACK_MODE_ONE] = R.drawable.modern_ic_repeat_one
        playbackModeIcons[PlayerConstants.PLAYBACK_MODE_ALL] = R.drawable.modern_ic_repeat
        playbackModeIcons[PlayerConstants.PLAYBACK_MODE_PAUSE] = R.drawable.modern_ic_repeat_pause
        playbackModeIcons[PlayerConstants.PLAYBACK_MODE_LIST] = R.drawable.modern_ic_repeat_list
        playbackModeIcons[PlayerConstants.PLAYBACK_MODE_SHUFFLE] = R.drawable.modern_ic_shuffle
        playbackModeIcons[PlayerConstants.PLAYBACK_MODE_REVERSE_LIST] = R.drawable.modern_ic_replay
    }

    @JvmStatic
    fun groupOf(actionId: Int, isTransport: Boolean): Int {
        if (isTransport) {
            return GROUP_TRANSPORT
        }

        return groups[actionId] ?: GROUP_OTHER
    }

    @JvmStatic
    fun shapeOf(actionId: Int): Int {
        return if (actionId == R.id.action_channel) SHAPE_AVATAR else SHAPE_ICON
    }

    /**
     * @return icon for the action state or 0 to keep the action's own icon
     */
    @JvmStatic
    fun iconOf(actionId: Int, active: Boolean): Int {
        val icons = icons[actionId] ?: return 0
        return if (active) icons[1] else icons[0]
    }

    @JvmStatic
    fun playbackModeIconOf(mode: Int): Int = playbackModeIcons[mode] ?: R.drawable.modern_ic_repeat

    private fun group(group: Int, row: PlayerButtons.Row) {
        for (button in row.buttons) {
            groups[PlayerButtons.getActionId(button)] = group
        }
    }

    private fun icon(actionId: Int, normal: Int, active: Int) {
        icons[actionId] = intArrayOf(normal, active)
    }
}
