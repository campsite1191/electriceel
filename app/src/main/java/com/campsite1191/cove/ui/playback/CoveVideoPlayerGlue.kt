package com.campsite1191.cove.ui.playback

import android.content.Context
import android.text.TextUtils
import androidx.core.content.ContextCompat
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.PlayerButtons
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChapterItem
import com.campsite1191.cove.playback.models.ui.SeekBarSegment
import com.campsite1191.cove.playback.ui.actions.PlaybackAction
import com.campsite1191.cove.playback.ui.glue.Action
import com.campsite1191.cove.playback.ui.glue.PlaybackControlsRow
import com.campsite1191.cove.playback.ui.glue.PlaybackRowPresenter
import com.campsite1191.cove.playback.ui.glue.PlayerAdapter
import com.campsite1191.cove.playback.ui.other.VideoPlayerGlue
import com.campsite1191.cove.playback.ui.other.VideoPlayerGlue.OnActionClickedListener
import com.campsite1191.cove.playback.ui.playerglue.tweaks.PlaybackTransportRowPresenter
import com.campsite1191.cove.ui.components.ColorScheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Player glue of the Cove interface: single controls row with Cove layouts.
 */
class CoveVideoPlayerGlue(
    context: Context,
    playerAdapter: PlayerAdapter,
    actionListener: OnActionClickedListener
) : VideoPlayerGlue(context, playerAdapter, actionListener) {
    /**
     * The Compose transport row over this glue's row (see ComposePlaybackController): it gets what
     * the row shows beyond the player itself.
     */
    var transportState: TransportState? = null
        set(value) {
            field = value
            value?.quality = qualityInfo.orEmpty()
            value?.segments = seekSegments
            value?.chapters = chaptersList
            publishPills()
        }

    private var qualityInfo: String? = null
    private var seekSegments: ImmutableList<SeekBarSegment> = persistentListOf()
    private var chaptersList: ImmutableList<ChapterItem> = persistentListOf()
    private var shownActions: List<PlaybackAction> = emptyList()

    override fun onCreateRowPresenter(): PlaybackRowPresenter {
        val presenter = super.onCreateRowPresenter()

        if (presenter is PlaybackTransportRowPresenter) {
            presenter.updateProgressColor(ColorScheme.accent(context))
            presenter.updateSecondaryProgressColor(ContextCompat.getColor(context, R.color.white_30))
        }

        return presenter
    }

    /**
     * Click an action by id (used by the shorts panel).
     * @return false if the action isn't known
     */
    fun performAction(actionId: Int): Boolean {
        val action = getPlaybackAction(actionId) ?: return false
        onPlaybackActionClicked(action)
        return true
    }

    fun isActionActive(actionId: Int): Boolean = (getPlaybackAction(actionId)?.indexProp ?: 0) > 0

    override fun onCreatePrimaryActions(adapter: MutableList<Any>) {
        super.onCreatePrimaryActions(adapter)
        adapter.removeAll { it !is Action || !isTransport(it) }
    }

    /** The three Leanback transport actions: play/pause, previous and next. */
    private fun isTransport(action: Action): Boolean = action is PlaybackControlsRow.PlayPauseAction ||
        action is PlaybackControlsRow.SkipNextAction ||
        action is PlaybackControlsRow.SkipPreviousAction

    override fun onCreateSecondaryActions(adapter: MutableList<Any>) {
        // The app-owned actions are what the Compose pills show: the Leanback action bar is not bound
        shownActions = getShownPlaybackActions(PlayerButtons.PLAYER_COVE)
        publishPills()
    }

    /** The shown actions, with the labels, icons and groups the pills draw. */
    private fun publishPills() {
        val state = transportState ?: return
        val pills = ArrayList<TransportPill>(shownActions.size)

        for (action in shownActions) {
            val actionId = action.id
            val label = if (!TextUtils.isEmpty(action.label1)) action.label1 else action.label2
            val description = if (TextUtils.isEmpty(action.label2)) action.label1 else action.label2

            action.group = ActionStyle.groupOf(actionId, false)
            pills.add(
                TransportPill(
                    action = action,
                    label = label,
                    contentDescription = description,
                    icon = action.icon,
                    group = action.group
                )
            )
        }

        state.pills = pills.toImmutableList()
    }

    override fun invalidatePlaybackAction(action: PlaybackAction?) {
        super.invalidatePlaybackAction(action)
        // The pills draw the action's own state (icon, label), so they follow every change
        publishPills()
    }

    override fun updateQualityInfo(info: String?) {
        super.updateQualityInfo(info)
        qualityInfo = info
        transportState?.quality = info ?: ""
    }

    override fun updateSeekBarSegments(segments: List<SeekBarSegment>?) {
        super.updateSeekBarSegments(segments)
        seekSegments = segments.orEmpty().toImmutableList()
        transportState?.segments = seekSegments
    }

    fun updateChapters(chapters: List<ChapterItem>?) {
        chaptersList = chapters.orEmpty().toImmutableList()
        transportState?.chapters = chaptersList
    }
}
