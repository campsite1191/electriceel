package com.campsite1191.cove.smartyoutubetv2.common.prefs

import com.campsite1191.cove.smartyoutubetv2.common.R

/**
 * The player buttons (Player > General > Button options, see [PlayerTweaksData.isPlayerButtonEnabled]) as each player lays
 * them out: its rows, each with its buttons in their default order. The buttons that are on are put in order in each row (see
 * [PlayerTweaksData.getPlayerButtonsOrder]). Not previous, play/pause and next: they're in no row, each player puts them
 * in the same place always.
 */
object PlayerButtons {
    /**
     * The player of the classic skin and of Hybrid (Classic player): two rows of buttons, under the progress bar
     */
    const val PLAYER_CLASSIC = 0

    /**
     * The player of the modern skin and of Hybrid: one row, previous, play/pause and next in the middle and the others in groups
     * on both sides (see SkinTraits#hasModernPlayer)
     */
    const val PLAYER_MODERN = 1
    const val PLAYER_COUNT = 2

    /**
     * The classic player's top row, after play/pause, previous and next. The clocks are here: the default buttons fill the other
     * row, whose bar shows 12 at most (see ControlBarPresenter.MAX_CONTROLS).
     */
    const val CLASSIC_TOP_ROW = 0
    const val CLASSIC_BOTTOM_ROW = 1

    /**
     * The modern player's start pill: avatar, description, timestamps, video links, subscription, auto-play, next frame
     */
    const val MODERN_LEFT = 0

    /**
     * The modern player's social buttons: in the pill of the side that keeps the two pills closest in width (see ModernControlBar)
     */
    const val MODERN_SOCIAL = 1

    /**
     * The modern player's end pill: everything else
     */
    const val MODERN_RIGHT = 2

    /**
     * Buttons of a row of a player, in their default order
     */
    class Row constructor(@JvmField val titleResId: Int, vararg buttons: Number) {
        @JvmField
        val buttons: List<Long> = List(buttons.size) { i -> buttons[i].toLong() }
    }

    private val ROWS: List<List<Row>> = listOf(
        listOf(
            Row(
                R.string.player_buttons_top_row, PlayerTweaksData.PLAYER_BUTTON_NEXT_FRAME, PlayerTweaksData.PLAYER_BUTTON_REPEAT_MODE,
                PlayerTweaksData.PLAYER_BUTTON_VIDEO_SPEED,
                PlayerTweaksData.PLAYER_BUTTON_CHAT, PlayerTweaksData.PLAYER_BUTTON_SEARCH,
                PlayerTweaksData.PLAYER_BUTTON_SEEK_INTERVAL,
                PlayerTweaksData.PLAYER_BUTTON_SOUND_OFF, PlayerTweaksData.PLAYER_BUTTON_AUDIO_ONLY,
                PlayerTweaksData.PLAYER_BUTTON_AFR, PlayerTweaksData.PLAYER_BUTTON_CLOCKS
            ),
            Row(
                R.string.player_buttons_bottom_row, PlayerTweaksData.PLAYER_BUTTON_HIGH_QUALITY,
                PlayerTweaksData.PLAYER_BUTTON_OPEN_CHANNEL,
                PlayerTweaksData.PLAYER_BUTTON_LIKE, PlayerTweaksData.PLAYER_BUTTON_DISLIKE, PlayerTweaksData.PLAYER_BUTTON_SUBTITLES,
                PlayerTweaksData.PLAYER_BUTTON_ADD_TO_PLAYLIST, PlayerTweaksData.PLAYER_BUTTON_SUBSCRIBE,
                PlayerTweaksData.PLAYER_BUTTON_VIDEO_INFO,
                PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS, PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS,
                PlayerTweaksData.PLAYER_BUTTON_PLAYBACK_QUEUE
            )
        ),
        listOf(
            Row(
                R.string.player_buttons_left, PlayerTweaksData.PLAYER_BUTTON_OPEN_CHANNEL,
                PlayerTweaksData.PLAYER_BUTTON_VIDEO_INFO,
                PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS, PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS,
                PlayerTweaksData.PLAYER_BUTTON_SUBSCRIBE,
                PlayerTweaksData.PLAYER_BUTTON_REPEAT_MODE, PlayerTweaksData.PLAYER_BUTTON_NEXT_FRAME
            ),
            Row(
                R.string.player_buttons_social, PlayerTweaksData.PLAYER_BUTTON_LIKE, PlayerTweaksData.PLAYER_BUTTON_DISLIKE,
                PlayerTweaksData.PLAYER_BUTTON_ADD_TO_PLAYLIST, PlayerTweaksData.PLAYER_BUTTON_PLAYBACK_QUEUE,
                PlayerTweaksData.PLAYER_BUTTON_CHAT
            ),
            Row(
                R.string.player_buttons_right, PlayerTweaksData.PLAYER_BUTTON_HIGH_QUALITY,
                PlayerTweaksData.PLAYER_BUTTON_SUBTITLES,
                PlayerTweaksData.PLAYER_BUTTON_VIDEO_SPEED,
                PlayerTweaksData.PLAYER_BUTTON_SEARCH,
                PlayerTweaksData.PLAYER_BUTTON_SEEK_INTERVAL,
                PlayerTweaksData.PLAYER_BUTTON_SOUND_OFF, PlayerTweaksData.PLAYER_BUTTON_AUDIO_ONLY,
                PlayerTweaksData.PLAYER_BUTTON_AFR, PlayerTweaksData.PLAYER_BUTTON_CLOCKS
            )
        )
    )

    /**
     * Each button: the id of its action in the player (0 for the ones in no row), its name in the settings
     */
    private val BUTTONS: MutableMap<Long, IntArray> = HashMap()

    init {
        button(PlayerTweaksData.PLAYER_BUTTON_AFR, R.id.action_afr, R.string.auto_frame_rate)
        button(PlayerTweaksData.PLAYER_BUTTON_SOUND_OFF, R.id.action_sound_off, R.string.action_sound_off)
        button(
            PlayerTweaksData.PLAYER_BUTTON_AUDIO_ONLY, R.id.action_audio_only,
            R.string.option_background_playback_only_audio
        )
        button(PlayerTweaksData.PLAYER_BUTTON_CHAT, R.id.action_chat, R.string.open_chat)
        button(PlayerTweaksData.PLAYER_BUTTON_SEEK_INTERVAL, R.id.action_seek_interval, R.string.seek_interval)
        button(PlayerTweaksData.PLAYER_BUTTON_NEXT_FRAME, R.id.action_next_frame, R.string.action_next_frame)
        button(PlayerTweaksData.PLAYER_BUTTON_VIDEO_INFO, R.id.action_info, R.string.action_video_info)
        button(PlayerTweaksData.PLAYER_BUTTON_TIMESTAMPS, R.id.action_timestamps, R.string.action_timestamps)
        button(PlayerTweaksData.PLAYER_BUTTON_VIDEO_LINKS, R.id.action_video_links, R.string.action_video_links)
        button(PlayerTweaksData.PLAYER_BUTTON_CLOCKS, R.id.action_clocks, R.string.action_auto_hide_clocks)
        button(PlayerTweaksData.PLAYER_BUTTON_PLAYBACK_QUEUE, R.id.action_playback_queue, R.string.action_playback_queue)
        button(PlayerTweaksData.PLAYER_BUTTON_OPEN_CHANNEL, R.id.action_channel, R.string.action_channel)
        button(PlayerTweaksData.PLAYER_BUTTON_SEARCH, R.id.action_search, R.string.action_search)
        button(PlayerTweaksData.PLAYER_BUTTON_VIDEO_SPEED, R.id.action_video_speed, R.string.action_video_speed)
        button(
            PlayerTweaksData.PLAYER_BUTTON_SUBTITLES, androidx.leanback.R.id.lb_control_closed_captioning,
            R.string.action_subtitles
        )
        button(PlayerTweaksData.PLAYER_BUTTON_SUBSCRIBE, R.id.action_subscribe, R.string.action_subscribe)
        button(PlayerTweaksData.PLAYER_BUTTON_LIKE, R.id.action_thumbs_up, R.string.action_like)
        button(PlayerTweaksData.PLAYER_BUTTON_DISLIKE, R.id.action_thumbs_down, R.string.action_dislike)
        button(PlayerTweaksData.PLAYER_BUTTON_ADD_TO_PLAYLIST, R.id.action_playlist_add, R.string.action_playlist_add)
        button(PlayerTweaksData.PLAYER_BUTTON_PLAY_PAUSE, 0, R.string.action_play_pause)
        button(PlayerTweaksData.PLAYER_BUTTON_REPEAT_MODE, R.id.action_repeat, R.string.action_repeat_mode)
        button(PlayerTweaksData.PLAYER_BUTTON_NEXT, 0, R.string.action_next)
        button(PlayerTweaksData.PLAYER_BUTTON_PREVIOUS, 0, R.string.action_previous)
        button(
            PlayerTweaksData.PLAYER_BUTTON_HIGH_QUALITY, androidx.leanback.R.id.lb_control_high_quality,
            R.string.playback_settings
        )
    }

    /**
     * @param player [PLAYER_CLASSIC] or [PLAYER_MODERN]
     */
    @JvmStatic
    fun getRows(player: Int): List<Row> = ROWS[player]

    /**
     * The buttons of all the rows of the player, in their default order
     */
    @JvmStatic
    fun getButtons(player: Int): List<Long> {
        val result = ArrayList<Long>()

        for (row in getRows(player)) {
            result.addAll(row.buttons)
        }

        return result
    }

    /**
     * @return the id of the button's action in the player, 0 for previous, play/pause and next
     */
    @JvmStatic
    fun getActionId(button: Long): Int {
        val values = BUTTONS[button]
        return values?.get(0) ?: 0
    }

    /**
     * @return the button's name in the settings, 0 for one that isn't a player button
     */
    @JvmStatic
    fun getTitle(button: Long): Int {
        val values = BUTTONS[button]
        return values?.get(1) ?: 0
    }

    private fun button(button: Number, actionId: Int, titleResId: Int) {
        BUTTONS[button.toLong()] = intArrayOf(actionId, titleResId)
    }
}
