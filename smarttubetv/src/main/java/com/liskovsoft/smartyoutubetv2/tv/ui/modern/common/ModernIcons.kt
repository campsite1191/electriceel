package com.liskovsoft.smartyoutubetv2.tv.ui.modern.common

import com.liskovsoft.smartyoutubetv2.common.R as CommonR

import androidx.annotation.DrawableRes
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.smartyoutubetv2.tv.R

/**
 * Navigation icons of the modern interface (Material Symbols Rounded).
 * Selected sections use the filled variant.
 */
object ModernIcons {
    private val sectionIcons = HashMap<Int, IntArray>()
    private val settingsIcons = HashMap<Int, Int>()

    init {
        put(MediaGroup.TYPE_HOME, R.drawable.modern_ic_home, R.drawable.modern_ic_home_filled)
        put(MediaGroup.TYPE_SHORTS, R.drawable.modern_ic_smart_display, R.drawable.modern_ic_smart_display_filled)
        put(MediaGroup.TYPE_SUBSCRIPTIONS, R.drawable.modern_ic_subscriptions, R.drawable.modern_ic_subscriptions_filled)
        put(MediaGroup.TYPE_HISTORY, R.drawable.modern_ic_history, R.drawable.modern_ic_history_filled)
        put(MediaGroup.TYPE_USER_PLAYLISTS, R.drawable.modern_ic_video_library, R.drawable.modern_ic_video_library_filled)
        put(MediaGroup.TYPE_MY_VIDEOS, R.drawable.modern_ic_playlist_play, R.drawable.modern_ic_playlist_play_filled)
        put(MediaGroup.TYPE_CHANNEL_UPLOADS, R.drawable.modern_ic_account_circle, R.drawable.modern_ic_account_circle_filled)
        put(MediaGroup.TYPE_PLAYBACK_QUEUE, R.drawable.modern_ic_queue_music, R.drawable.modern_ic_queue_music_filled)
        put(MediaGroup.TYPE_NOTIFICATIONS, R.drawable.modern_ic_notifications, R.drawable.modern_ic_notifications_filled)
        put(MediaGroup.TYPE_MUSIC, R.drawable.modern_ic_music_note, R.drawable.modern_ic_music_note_filled)
        put(MediaGroup.TYPE_GAMING, R.drawable.modern_ic_sports_esports, R.drawable.modern_ic_sports_esports_filled)
        put(MediaGroup.TYPE_NEWS, R.drawable.modern_ic_newspaper, R.drawable.modern_ic_newspaper_filled)
        put(MediaGroup.TYPE_LIVE, R.drawable.modern_ic_sensors, R.drawable.modern_ic_sensors_filled)
        put(MediaGroup.TYPE_SPORTS, R.drawable.modern_ic_trophy, R.drawable.modern_ic_trophy_filled)
        put(MediaGroup.TYPE_MOVIES, R.drawable.modern_ic_movie, R.drawable.modern_ic_movie_filled)
        put(MediaGroup.TYPE_WATCH_LATER, R.drawable.modern_ic_schedule, R.drawable.modern_ic_schedule_filled)
        put(MediaGroup.TYPE_HIDDEN_VIDEOS, R.drawable.modern_ic_visibility_off, R.drawable.modern_ic_visibility_off_filled)
        put(MediaGroup.TYPE_KIDS_HOME, R.drawable.modern_ic_child_care, R.drawable.modern_ic_child_care_filled)
        put(MediaGroup.TYPE_BLOCKED_CHANNELS, R.drawable.modern_ic_block, R.drawable.modern_ic_block_filled)
        put(MediaGroup.TYPE_BLOCKED_AI_CHANNELS, R.drawable.modern_ic_block, R.drawable.modern_ic_block_filled)
        put(MediaGroup.TYPE_SETTINGS, R.drawable.modern_ic_settings, R.drawable.modern_ic_settings_filled)

        settingsIcons[CommonR.drawable.settings_account] = R.drawable.modern_ic_account_circle
        settingsIcons[CommonR.drawable.settings_app] = R.drawable.modern_ic_apps
        settingsIcons[CommonR.drawable.settings_main_ui] = R.drawable.modern_ic_dashboard
        settingsIcons[CommonR.drawable.settings_player] = R.drawable.modern_ic_play_circle
        settingsIcons[CommonR.drawable.settings_afr] = R.drawable.modern_ic_60fps_select
        settingsIcons[CommonR.drawable.settings_subtitles] = R.drawable.modern_ic_closed_caption
        settingsIcons[CommonR.drawable.settings_search] = R.drawable.modern_ic_search
        settingsIcons[CommonR.drawable.settings_block] = R.drawable.modern_ic_block
        settingsIcons[CommonR.drawable.settings_dearrow] = R.drawable.modern_ic_swap_vert
        settingsIcons[CommonR.drawable.settings_about] = R.drawable.modern_ic_info
    }

    @JvmStatic
    @DrawableRes
    fun forSection(mediaGroupType: Int, selected: Boolean): Int {
        val icons = sectionIcons[mediaGroupType]
            ?: return if (selected) R.drawable.modern_ic_push_pin_filled else R.drawable.modern_ic_push_pin
        return if (selected) icons[1] else icons[0]
    }

    /**
     * The icon of a tab of a channel's page (one of MediaItem.CHANNEL_TAB_*), as YouTube draws it.
     */
    @JvmStatic
    @DrawableRes
    fun forChannelTab(channelTab: Int): Int {
        return when (channelTab) {
            MediaItem.CHANNEL_TAB_VIDEOS -> R.drawable.modern_ic_smart_display
            MediaItem.CHANNEL_TAB_SHORTS -> R.drawable.modern_ic_shorts
            MediaItem.CHANNEL_TAB_LIVE -> R.drawable.modern_ic_sensors
            MediaItem.CHANNEL_TAB_PODCASTS -> R.drawable.modern_ic_podcasts
            MediaItem.CHANNEL_TAB_PLAYLISTS -> R.drawable.modern_ic_playlist_play
            MediaItem.CHANNEL_TAB_RELEASES -> R.drawable.modern_ic_album
            MediaItem.CHANNEL_TAB_COURSES -> R.drawable.modern_ic_school
            else -> R.drawable.modern_ic_video_library
        }
    }

    /**
     * Modern counterpart of a settings category icon, 0 when there is none.
     */
    @JvmStatic
    @DrawableRes
    fun forSettings(@DrawableRes legacyIcon: Int): Int = settingsIcons[legacyIcon] ?: 0

    private fun put(
        mediaGroupType: Int,
        @DrawableRes outlined: Int,
        @DrawableRes filled: Int,
    ) {
        sectionIcons[mediaGroupType] = intArrayOf(outlined, filled)
    }
}
