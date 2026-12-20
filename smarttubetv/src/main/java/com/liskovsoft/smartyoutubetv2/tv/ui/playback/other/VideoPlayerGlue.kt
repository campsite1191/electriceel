package com.liskovsoft.smartyoutubetv2.tv.ui.playback.other

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Log
import android.view.KeyEvent
import android.view.View
import androidx.core.content.ContextCompat
import androidx.leanback.media.PlaybackGlueHost
import androidx.leanback.media.PlayerAdapter
import androidx.leanback.widget.Action
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.ObjectAdapter
import androidx.leanback.widget.PlaybackControlsRow
import androidx.leanback.widget.PlaybackControlsRow.MultiAction
import androidx.leanback.widget.PlaybackRowPresenter
import com.bumptech.glide.Glide
import com.bumptech.glide.request.target.SimpleTarget
import com.bumptech.glide.request.transition.Transition
import com.liskovsoft.sharedutils.helpers.KeyHelpers
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerButtons
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.MaxControlsVideoPlayerGlue
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.PlaybackTransportRowPresenter
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.widget.OnActionLongClickedListener
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.AFRAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.ActionHelpers
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.AudioOnlyAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.ChannelAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.ChatAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.ClocksAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.ClosedCaptioningAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.HighQualityAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.NextFrameAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.PlaybackModeAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.PlaybackQueueAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.PlaylistAddAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.SearchAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.SeekIntervalAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.SoundOffAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.SubscribeAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.ThumbsDownAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.ThumbsUpAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.TimestampsAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.TwoStateAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.VideoInfoAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.VideoLinksAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.VideoSpeedAction
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.VideoStatsAction
import com.liskovsoft.smartyoutubetv2.tv.util.ChannelAvatars
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil
import java.util.concurrent.TimeUnit

/**
 * Manages customizing the actions in the [PlaybackControlsRow]. Adds and manages the
 * following actions to the primary and secondary controls:
 *
 *  * [PlaybackControlsRow.RepeatAction]
 *  * [PlaybackControlsRow.ThumbsDownAction]
 *  * [PlaybackControlsRow.ThumbsUpAction]
 *  * [PlaybackControlsRow.SkipPreviousAction]
 *  * [PlaybackControlsRow.SkipNextAction]
 *  * [PlaybackControlsRow.FastForwardAction]
 *  * [PlaybackControlsRow.RewindAction]
 *
 * Note that the superclass, [androidx.leanback.media.PlaybackTransportControlGlue], manages the playback controls
 * row.
 */
open class VideoPlayerGlue(
    context: Context,
    playerAdapter: PlayerAdapter,
    private val actionListener: OnActionClickedListener
) : MaxControlsVideoPlayerGlue<PlayerAdapter>(context, playerAdapter), OnActionLongClickedListener {
    private companion object {
        private val TEN_SECONDS = TimeUnit.SECONDS.toMillis(10)
        private val TAG = VideoPlayerGlue::class.java.simpleName
    }

    private val skipPreviousAction = PlaybackControlsRow.SkipPreviousAction(context)
    private val skipNextAction = PlaybackControlsRow.SkipNextAction(context)
    private val fastForwardAction = PlaybackControlsRow.FastForwardAction(context)
    private val rewindAction = PlaybackControlsRow.RewindAction(context)
    private val actions = HashMap<Int, Action>()
    private val playerTweaksData = PlayerTweaksData.instance(getContext())
    private val generalData = GeneralData.instance(getContext())
    private var previousAction = KeyEvent.ACTION_UP

    // A load started for an earlier video doesn't replace the avatar of the next one
    private var channelIconRequest = 0

    init {
        val thumbsUpAction = ThumbsUpAction(context)
        val thumbsDownAction = ThumbsDownAction(context)
        thumbsUpAction.setBoundAction(thumbsDownAction)
        thumbsDownAction.setBoundAction(thumbsUpAction)
        putAction(thumbsUpAction)
        putAction(thumbsDownAction)

        putAction(HighQualityAction(context))
        putAction(PlaybackModeAction(context))
        putAction(ChannelAction(context))
        putAction(ClosedCaptioningAction(context))
        putAction(PlaylistAddAction(context))
        putAction(SubscribeAction(context))
        putAction(VideoInfoAction(context))
        putAction(VideoSpeedAction(context))
        putAction(VideoStatsAction(context))
        putAction(SearchAction(context))
        putAction(AFRAction(context))
        putAction(ChatAction(context))
        putAction(PlaybackQueueAction(context))
        putAction(SeekIntervalAction(context))
        putAction(SoundOffAction(context))
        putAction(AudioOnlyAction(context))
        putAction(NextFrameAction(context))
        putAction(TimestampsAction(context))
        putAction(VideoLinksAction(context))
        putAction(ClocksAction(context))
    }

    override fun onCreatePrimaryActions(adapter: ArrayObjectAdapter) {
        val shownActions = getShownActions(PlayerButtons.PLAYER_CLASSIC, PlayerButtons.CLASSIC_TOP_ROW)

        // Order matters, super.onCreatePrimaryActions() will create the play / pause action.
        // Will display as follows:
        // play/pause, previous, rewind, fast forward, next
        //   > /||      |<        <<        >>         >|
        if (playerTweaksData.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_PLAY_PAUSE.toLong())) {
            super.onCreatePrimaryActions(adapter)
        }

        // While the row is in its default order, next frame stays where it always was: between play/pause and previous
        val nextFrame = actions[com.liskovsoft.smartyoutubetv2.common.R.id.action_next_frame]
        if (!playerTweaksData.isPlayerButtonsRowReordered(PlayerButtons.PLAYER_CLASSIC, PlayerButtons.CLASSIC_TOP_ROW)
            && nextFrame != null && shownActions.remove(nextFrame)
        ) {
            adapter.add(nextFrame)
        }

        if (playerTweaksData.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_PREVIOUS.toLong())) {
            adapter.add(skipPreviousAction)
        }
        //adapter.add(mRewindAction);
        //adapter.add(mFastForwardAction);
        if (playerTweaksData.isPlayerButtonEnabled(PlayerTweaksData.PLAYER_BUTTON_NEXT.toLong())) {
            adapter.add(skipNextAction)
        }

        // The others of the row, in their order
        adapter.addAll(adapter.size(), shownActions)
    }

    override fun onCreateSecondaryActions(adapter: ArrayObjectAdapter) {
        // Does nothing
        super.onCreateSecondaryActions(adapter)

        // MAX: 7 items. But with custom modification it supports more.
        // Origin: {@link androidx.leanback.widget.ControlBarPresenter#MAX_CONTROLS}
        // Custom mod: {@link com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.ControlBarPresenter#MAX_CONTROLS}

        adapter.addAll(adapter.size(), getShownActions(PlayerButtons.PLAYER_CLASSIC, PlayerButtons.CLASSIC_BOTTOM_ROW))
    }

    /**
     * The buttons of the player that are on, in its order (Player buttons, see PlayerTweaksData#getPlayerButtonsOrder)
     *
     * @param player [PlayerButtons.PLAYER_CLASSIC] or [PlayerButtons.PLAYER_MODERN]
     */
    protected open fun getShownActions(player: Int): List<Action> {
        return getShownActions(player, PlayerButtons.getButtons(player))
    }

    /**
     * The buttons of a row of the player that are on, in its order
     *
     * @param row e.g. [PlayerButtons.CLASSIC_TOP_ROW]
     */
    protected open fun getShownActions(player: Int, row: Int): MutableList<Action> {
        return getShownActions(player, PlayerButtons.getRows(player).get(row).buttons)
    }

    private fun getShownActions(player: Int, buttons: List<Long>): MutableList<Action> {
        val result = ArrayList<Action>()

        for (button in playerTweaksData.getPlayerButtonsOrder(player)) {
            if (!buttons.contains(button) || !isButtonShown(button)) {
                continue
            }

            val action = actions[PlayerButtons.getActionId(button)]

            if (action != null) {
                result.add(action)
            }
        }

        return result
    }

    private fun isButtonShown(button: Long): Boolean {
        // The clocks only while there's a corner clock to hide
        return playerTweaksData.isPlayerButtonEnabled(button) && (button != PlayerTweaksData.PLAYER_BUTTON_CLOCKS || hasCornerClocks())
    }

    private fun hasCornerClocks(): Boolean {
        val playerData = PlayerData.instance(getContext())
        return playerData.isGlobalClockEnabled() || playerData.isGlobalEndingTimeEnabled()
    }

    override fun onCreateRowPresenter(): PlaybackRowPresenter {
        val rowPresenter = super.onCreateRowPresenter()

        (rowPresenter as PlaybackTransportRowPresenter).setOnActionLongClickedListener(this)

        return rowPresenter
    }

    override fun onActionClicked(action: Action) {
        if (!dispatchAction(action)) {
            // Super class handles play/pause and delegates to abstract methods next()/previous().
            super.onActionClicked(action)
        }
    }

    override fun onActionLongClicked(action: Action): Boolean {
        return dispatchLongClickAction(action)
    }

    override fun play() {
        super.play()
    }

    override fun pause() {
        super.pause()
    }

    override fun next() {
        actionListener.onNext()
    }

    override fun previous() {
        actionListener.onPrevious()
    }

    fun togglePlayback() {
        if (isPlaying()) {
            pause()
        } else {
            play()
        }
    }

    /** Skips backwards 10 seconds. */
    fun rewind() {
        var newPosition = currentPosition - TEN_SECONDS
        newPosition = newPosition.coerceAtLeast(0L)
        playerAdapter.seekTo(newPosition)
    }

    /** Skips forward 10 seconds. */
    fun fastForward() {
        if (duration > -1) {
            val newPosition = Math.min(currentPosition + TEN_SECONDS, duration)
            playerAdapter.seekTo(newPosition)
        }
    }

    fun getButtonState(buttonId: Int): Int {
        return getActionIndex(actions[buttonId])
    }

    fun setButtonState(buttonId: Int, buttonState: Int) {
        setActionIndex(actions[buttonId], buttonState)
    }

    /**
     * A collaboration's first two channels as a group, of the size of one avatar (see ChannelAvatars)
     */
    fun setChannelIcons(iconUrls: List<String>?) {
        val channelAction = actions[com.liskovsoft.smartyoutubetv2.common.R.id.action_channel] as ChannelAction?

        if (channelAction == null) {
            return
        }

        val request = ++channelIconRequest

        if (iconUrls == null || iconUrls.isEmpty()) {
            channelAction.setIcon(ContextCompat.getDrawable(getContext(), com.liskovsoft.smartyoutubetv2.common.R.drawable.action_channel))
            invalidateUi(channelAction)
            return
        }

        val originIcon = channelAction.icon

        if (iconUrls.size > 1) {
            ChannelAvatars.loadGroup(
                getContext(), iconUrls,
                Math.min(originIcon.intrinsicWidth, originIcon.intrinsicHeight)
            ) { avatar ->
                if (avatar != null && request == channelIconRequest) {
                    setChannelIcon(channelAction, avatar)
                }
            }
            return
        }

        Glide.with(getContext())
            .load(iconUrls[0])
            .apply(ViewUtil.glideOptions())
            .circleCrop() // resize image
            .into(object : SimpleTarget<Drawable>(originIcon.intrinsicWidth, originIcon.intrinsicHeight) {
                override fun onResourceReady(resource: Drawable, transition: Transition<in Drawable>?) {
                    if (request == channelIconRequest) {
                        setChannelIcon(channelAction, resource)
                    }
                }
            })
    }

    private fun setChannelIcon(channelAction: ChannelAction, avatar: Drawable) {
        channelAction.setIcon(avatar)
        channelAction.padding = 3
        invalidateUi(channelAction)
    }

    fun setNextTitle(title: CharSequence?) {
        skipNextAction.setLabel1(title ?: getContext().getString(com.liskovsoft.smartyoutubetv2.common.R.string.lb_playback_controls_skip_next))
        invalidateUi(skipNextAction)
    }

    override fun setVideo(video: Video?) {
        super.setVideo(video)

        // The comment count on the label of the comments button (shown on focus with the button tooltips)
        val chatAction = actions[com.liskovsoft.smartyoutubetv2.common.R.id.action_chat] as ChatAction?

        if (chatAction != null && chatAction.setCount(if (video != null) video.commentCount else null)) {
            invalidateUi(chatAction)
        }
    }

    override fun onKey(v: View?, keyCode: Int, event: KeyEvent): Boolean {
        // Holding the key steps frame after frame (slow motion), so its repeats aren't dropped like other keys'
        if (KeyHelpers.isNextFrameKey(keyCode) && event.repeatCount > 0) {
            return event.action == KeyEvent.ACTION_DOWN && actionListener.onKeyDown(keyCode)
        }

        if (!isSingleKeyDown(event.action)) {
            return false
        }

        var handled = actionListener.onKeyDown(keyCode)

        if (!handled) {
            val action = findAction(keyCode)

            handled = dispatchAction(action)
        }

        // Ignore result to give a chance to handle this event in
        // com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.maxcontrols.PlaybackTransportRowPresenter.ViewHolder
        return handled || super.onKey(v, keyCode, event)
    }

    /**
     * Fixing sticky key press?
     *
     * Notify key down only when there are paired action available.
     */
    private fun isSingleKeyDown(action: Int): Boolean {
        val result = action == KeyEvent.ACTION_DOWN && previousAction == KeyEvent.ACTION_UP
        previousAction = action
        return result
    }

    private fun dispatchAction(action: Action?): Boolean {
        if (action == null) {
            return false
        }

        if (checkShortActionDisabled(action)) {
            return true
        }

        var handled = false

        // Primary actions are handled manually.
        if (action === rewindAction) {
            rewind()
            handled = true
        } else if (action === fastForwardAction) {
            fastForward()
            handled = true
        } else if (actions.containsKey(action.id.toInt())) {
            actionListener.onAction(action.id.toInt(), getActionIndex(action))
            handled = true
        }

        if (handled) {
            invalidateUi(action)

            if (action is TwoStateAction) {
                invalidateUi(action.getBoundAction())
            }
        }

        return handled
    }

    private fun dispatchLongClickAction(action: Action?): Boolean {
        if (action == null) {
            return false
        }

        if (checkLongActionDisabled(action)) {
            return false
        }

        var handled = false

        if (actions.containsKey(action.id.toInt())) {
            actionListener.onLongAction(action.id.toInt(), getActionIndex(action))
            handled = true
        }

        return handled
    }

    /**
     * Properly handle ui changes of multi-action buttons
     */
    private fun invalidateUi(action: Action?) {
        if (action != null) {
            // Notify adapter of action changes to handle primary actions, such as, play/pause.
            notifyActionChanged(
                action,
                getControlsRow().getPrimaryActionsAdapter() as ArrayObjectAdapter?
            )

            // Notify adapter of action changes to handle secondary actions, such as, thumbs up/down and repeat.
            notifyActionChanged(
                action,
                getControlsRow().getSecondaryActionsAdapter() as ArrayObjectAdapter?
            )
        }
    }

    private fun notifyActionChanged(action: Action, adapter: ArrayObjectAdapter?) {
        if (adapter != null) {
            val index = adapter.indexOf(action)
            if (index >= 0) {
                adapter.notifyArrayItemRangeChanged(index, 1)
            }
        }
    }

    private fun findAction(keyCode: Int): Action? {
        var action: Action? = null
        val controlsRow = getControlsRow()

        if (controlsRow != null) {
            val primaryActionsAdapter: ObjectAdapter = controlsRow.getPrimaryActionsAdapter()
            action = controlsRow.getActionForKeyCode(primaryActionsAdapter, keyCode)

            if (action == null) {
                action = controlsRow.getActionForKeyCode(controlsRow.getSecondaryActionsAdapter(), keyCode)
            }
        }

        return action
    }

    private fun putAction(action: Action) {
        actions[action.id.toInt()] = action
    }

    private fun getActionIndex(action: Action?): Int {
        if (action is MultiAction) {
            return action.index
        }

        return 0
    }

    private fun setActionIndex(action: Action?, actionIndex: Int) {
        if (actionIndex == -1) { // button disabled
            disableAction(action!!)
        } else if (action is MultiAction) {
            action.setIndex(actionIndex)
            invalidateUi(action)

            // TwoStateAction.setIndex(ON) turns its bound action OFF (like/dislike), so redraw that one too.
            // Without it a key remap (e.g. Channel Up/Down -> Like/Dislike) leaves both buttons drawn as on.
            if (action is TwoStateAction) {
                invalidateUi(action.getBoundAction())
            }
        }
    }

    private fun disableAction(action: Action) {
        val icon = action.icon
        action.setIcon(ActionHelpers.createDrawable(getContext(), icon as BitmapDrawable?, ActionHelpers.getIconGrayedOutColor(getContext())))
        invalidateUi(action)
    }

    /**
     * Long press actions usually more important than short ones. So, try to use it first in case long click is disabled.
     */
    private fun checkShortActionDisabled(action: Action): Boolean {
        if (!generalData.isOkButtonLongPressDisabled() && playerTweaksData.isButtonLongClickEnabled()) {
            return false
        }

        return (action === actions[androidx.leanback.R.id.lb_control_closed_captioning] || action === actions[com.liskovsoft.smartyoutubetv2.common.R.id.action_video_speed]) &&
            dispatchLongClickAction(action) // replace short with long
    }

    private fun checkLongActionDisabled(action: Action): Boolean {
        if (!generalData.isOkButtonLongPressDisabled() && playerTweaksData.isButtonLongClickEnabled()) {
            return false
        }

        return action.id == com.liskovsoft.smartyoutubetv2.common.R.id.action_chat.toLong()
    }

    override fun onAttachedToHost(host: PlaybackGlueHost) {
        super.onAttachedToHost(host)

        Log.d(TAG, "On attached to host")
    }

    override fun onTopEdgeFocused() {
        actionListener.onTopEdgeFocused()
    }

    override fun onSeekUiChanged() {
        actionListener.onSeekUiChanged()
    }

    override fun onLiveClicked() {
        actionListener.onLive()
    }

    /** Listens for when skip to next and previous actions have been dispatched. */
    interface OnActionClickedListener {
        /** Skip to the previous item in the queue. */
        fun onPrevious()

        /** Skip to the next item in the queue. */
        fun onNext()

        /**
         * The live indicator clicked: to the live position of a live stream (#135)
         */
        fun onLive()

        fun onPlay()

        fun onPause()

        fun onAction(actionId: Int, actionIndex: Int)

        fun onLongAction(actionId: Int, actionIndex: Int)

        fun onTopEdgeFocused()

        fun onKeyDown(keyCode: Int): Boolean

        /**
         * The seek bar and its preview alone came or went, or a seek with them ended (see MaxControlsVideoPlayerGlue#isSeekUiShown)
         */
        fun onSeekUiChanged() {
        }
    }
}
