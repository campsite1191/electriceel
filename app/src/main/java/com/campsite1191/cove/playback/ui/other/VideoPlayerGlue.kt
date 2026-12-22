package com.campsite1191.cove.playback.ui.other

import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint

import com.campsite1191.cove.di.GeneralDataEntryPoint

import com.campsite1191.cove.di.PlayerDataEntryPoint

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
import androidx.leanback.widget.PlaybackRowPresenter
import coil3.asDrawable
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.transform.CircleCropTransformation
import com.campsite1191.cove.util.helpers.KeyHelpers
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.PlayerButtons
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.playback.ui.playerglue.tweaks.MaxControlsVideoPlayerGlue
import com.campsite1191.cove.playback.ui.playerglue.tweaks.PlaybackTransportRowPresenter
import com.campsite1191.cove.ui.mod.leanback.widget.OnActionLongClickedListener
import com.campsite1191.cove.playback.ui.actions.AFRAction
import com.campsite1191.cove.playback.ui.actions.ActionHelpers
import com.campsite1191.cove.playback.ui.actions.AudioOnlyAction
import com.campsite1191.cove.playback.ui.actions.ChannelAction
import com.campsite1191.cove.playback.ui.actions.ChatAction
import com.campsite1191.cove.playback.ui.actions.ClocksAction
import com.campsite1191.cove.playback.ui.actions.ClosedCaptioningAction
import com.campsite1191.cove.playback.ui.actions.HighQualityAction
import com.campsite1191.cove.playback.ui.actions.LeanbackPlaybackAction
import com.campsite1191.cove.playback.ui.actions.NextFrameAction
import com.campsite1191.cove.playback.ui.actions.PlaybackAction
import com.campsite1191.cove.playback.ui.actions.PlaybackModeAction
import com.campsite1191.cove.playback.ui.actions.PlaybackQueueAction
import com.campsite1191.cove.playback.ui.actions.PlaylistAddAction
import com.campsite1191.cove.playback.ui.actions.SearchAction
import com.campsite1191.cove.playback.ui.actions.SeekIntervalAction
import com.campsite1191.cove.playback.ui.actions.SoundOffAction
import com.campsite1191.cove.playback.ui.actions.SubscribeAction
import com.campsite1191.cove.playback.ui.actions.ThumbsDownAction
import com.campsite1191.cove.playback.ui.actions.ThumbsUpAction
import com.campsite1191.cove.playback.ui.actions.TimestampsAction
import com.campsite1191.cove.playback.ui.actions.TwoStateAction
import com.campsite1191.cove.playback.ui.actions.VideoInfoAction
import com.campsite1191.cove.playback.ui.actions.VideoLinksAction
import com.campsite1191.cove.playback.ui.actions.VideoSpeedAction
import com.campsite1191.cove.util.ChannelAvatars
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
    private val actions = HashMap<Int, PlaybackAction>()
    private val leanbackActions = HashMap<Int, LeanbackPlaybackAction>()
    private val playerTweaksData = PlayerTweaksDataEntryPoint.from(getContext())
    private val generalData = GeneralDataEntryPoint.from(getContext())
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
        val nextFrame = actions[com.campsite1191.cove.R.id.action_next_frame]?.let { leanbackActions[it.id] }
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
        // Custom mod: {@link com.campsite1191.cove.playback.ui.playerglue.ControlBarPresenter#MAX_CONTROLS}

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

        for (action in getShownPlaybackActions(player, buttons)) {
            val leanbackAction = leanbackActions[action.id]
            if (leanbackAction != null) {
                result.add(leanbackAction)
            }
        }

        return result
    }

    /**
     * The app-owned actions of the player that are on, in its order: what the modern player shows.
     */
    protected fun getShownPlaybackActions(player: Int): MutableList<PlaybackAction> {
        return getShownPlaybackActions(player, PlayerButtons.getButtons(player))
    }

    protected fun getShownPlaybackActions(player: Int, row: Int): MutableList<PlaybackAction> {
        return getShownPlaybackActions(player, PlayerButtons.getRows(player).get(row).buttons)
    }

    private fun getShownPlaybackActions(player: Int, buttons: List<Long>): MutableList<PlaybackAction> {
        val result = ArrayList<PlaybackAction>()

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
        val playerData = PlayerDataEntryPoint.from(getContext())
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

    override fun onActionLongClicked(action: PlaybackAction): Boolean {
        return dispatchLongClickAction(action)
    }

    /**
     * Clicks an app-owned action (the modern Compose pills): the classic row dispatches it through
     * its Leanback bridge, so both paths share the same handling.
     */
    fun onPlaybackActionClicked(action: PlaybackAction) {
        val leanbackAction = leanbackActions[action.id]
        if (leanbackAction != null) {
            onActionClicked(leanbackAction)
        } else {
            action.onClick?.invoke(action)
        }
    }

    /** Long clicks an app-owned action (the modern Compose pills). */
    fun onPlaybackActionLongClicked(action: PlaybackAction): Boolean {
        val leanbackAction = leanbackActions[action.id]
        return if (leanbackAction != null) {
            onActionLongClicked(leanbackAction.delegate)
        } else {
            action.onLongClick?.invoke(action) ?: false
        }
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
        return actions[buttonId]?.getIndex() ?: 0
    }

    fun setButtonState(buttonId: Int, buttonState: Int) {
        val action = actions[buttonId] ?: return

        if (buttonState == -1) { // button disabled
            disablePlaybackAction(action)
        } else if (action.getActionCount() > 0) {
            action.enabled = true
            action.setIndex(buttonState)
            invalidatePlaybackAction(action)

            // TwoStateAction.setIndex(ON) turns its bound action OFF (like/dislike), so redraw that one too.
            // Without it a key remap (e.g. Channel Up/Down -> Like/Dislike) leaves both buttons drawn as on.
            if (action is TwoStateAction) {
                invalidatePlaybackAction(action.getBoundAction())
            }
        }
    }

    /**
     * A collaboration's first two channels as a group, of the size of one avatar (see ChannelAvatars)
     */
    fun setChannelIcons(iconUrls: List<String>?) {
        val channelAction = actions[com.campsite1191.cove.R.id.action_channel] as ChannelAction?

        if (channelAction == null) {
            return
        }

        val request = ++channelIconRequest

        if (iconUrls == null || iconUrls.isEmpty()) {
            channelAction.icon = ContextCompat.getDrawable(getContext(), com.campsite1191.cove.R.drawable.action_channel)
            invalidatePlaybackAction(channelAction)
            return
        }

        val originIcon = channelAction.icon!!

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

        getContext().imageLoader.enqueue(
            ImageRequest.Builder(getContext())
                .data(iconUrls[0])
                .size(originIcon.intrinsicWidth, originIcon.intrinsicHeight)
                .transformations(CircleCropTransformation()) // resize image
                .diskCachePolicy(CachePolicy.DISABLED)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .target(
                    onSuccess = { image ->
                        if (request == channelIconRequest) {
                            setChannelIcon(channelAction, image.asDrawable(getContext().resources))
                        }
                    }
                )
                .build()
        )
    }

    private fun setChannelIcon(channelAction: ChannelAction, avatar: Drawable) {
        channelAction.icon = avatar
        channelAction.padding = 3
        invalidatePlaybackAction(channelAction)
    }

    fun setNextTitle(title: CharSequence?) {
        skipNextAction.setLabel1(title ?: getContext().getString(com.campsite1191.cove.R.string.lb_playback_controls_skip_next))
        invalidateUi(skipNextAction)
    }

    override fun setVideo(video: Video?) {
        super.setVideo(video)

        // The comment count on the label of the comments button (shown on focus with the button tooltips)
        val chatAction = actions[com.campsite1191.cove.R.id.action_chat] as ChatAction?

        if (video != null && chatAction != null && chatAction.setCount(video.commentCount)) {
            invalidatePlaybackAction(chatAction)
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
        // com.campsite1191.cove.playback.ui.playerglue.maxcontrols.PlaybackTransportRowPresenter.ViewHolder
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

        // The app-owned action behind the classic row's bridge
        if (action is LeanbackPlaybackAction) {
            val playbackAction = action.delegate

            if (checkShortActionDisabled(playbackAction)) {
                return true
            }

            val handled = playbackAction.onClick?.invoke(playbackAction) ?: false

            if (handled) {
                invalidatePlaybackAction(playbackAction)

                if (playbackAction is TwoStateAction) {
                    invalidatePlaybackAction(playbackAction.getBoundAction())
                }
            }

            return handled
        }

        var handled = false

        // Primary actions are handled manually.
        if (action === rewindAction) {
            rewind()
            handled = true
        } else if (action === fastForwardAction) {
            fastForward()
            handled = true
        }

        if (handled) {
            invalidateUi(action)
        }

        return handled
    }

    private fun dispatchPlaybackAction(action: PlaybackAction): Boolean {
        if (actions[action.id] !== action) {
            return false
        }

        actionListener.onAction(action.id, action.getIndex())
        return true
    }

    private fun dispatchLongClickAction(action: PlaybackAction): Boolean {
        // Only actions the classic row bridges are handled, as before: match the bridge's own
        // delegate, not just an action that shares its id.
        val leanbackAction = leanbackActions[action.id]
        if (leanbackAction?.delegate !== action) {
            return false
        }

        if (checkLongActionDisabled(action)) {
            return false
        }

        return action.onLongClick?.invoke(action) ?: false
    }

    private fun dispatchLongClickPlaybackAction(action: PlaybackAction): Boolean {
        if (actions[action.id] !== action) {
            return false
        }

        actionListener.onLongAction(action.id, action.getIndex())
        return true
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

    /** Mirrors the app-owned action into the classic row's bridge, then redraws it. */
    private fun invalidatePlaybackAction(action: PlaybackAction?) {
        if (action != null) {
            val leanbackAction = leanbackActions[action.id]
            if (leanbackAction != null) {
                leanbackAction.sync()
                invalidateUi(leanbackAction)
            }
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

    private fun putAction(action: PlaybackAction) {
        actions[action.id] = action
        leanbackActions[action.id] = LeanbackPlaybackAction(action)

        action.onClick = { dispatchPlaybackAction(it) }
        action.onLongClick = { dispatchLongClickPlaybackAction(it) }
    }

    private fun disablePlaybackAction(action: PlaybackAction) {
        action.enabled = false
        val icon = action.icon
        action.icon = ActionHelpers.createDrawable(
            getContext(),
            icon as BitmapDrawable?,
            ActionHelpers.getIconGrayedOutColor(getContext())
        )
        invalidatePlaybackAction(action)
    }

    /**
     * Long press actions usually more important than short ones. So, try to use it first in case long click is disabled.
     */
    private fun checkShortActionDisabled(action: PlaybackAction): Boolean {
        if (!generalData.isOkButtonLongPressDisabled() && playerTweaksData.isButtonLongClickEnabled()) {
            return false
        }

        return (action.id == androidx.leanback.R.id.lb_control_closed_captioning || action.id == com.campsite1191.cove.R.id.action_video_speed) &&
            (action.onLongClick?.invoke(action) ?: false) // replace short with long
    }

    private fun checkLongActionDisabled(action: PlaybackAction): Boolean {
        if (!generalData.isOkButtonLongPressDisabled() && playerTweaksData.isButtonLongClickEnabled()) {
            return false
        }

        return action.id == com.campsite1191.cove.R.id.action_chat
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
