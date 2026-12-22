package com.campsite1191.cove.ui.modern.playback

import android.content.Context
import android.text.TextUtils
import androidx.core.content.ContextCompat
import androidx.leanback.media.PlayerAdapter
import androidx.leanback.widget.Action
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.ItemAlignmentFacet
import androidx.leanback.widget.ObjectAdapter
import androidx.leanback.widget.PlaybackRowPresenter
import com.campsite1191.cove.playback.models.ui.SeekBarSegment
import com.campsite1191.cove.playback.ui.actions.PlaybackAction
import com.campsite1191.cove.config.prefs.PlayerButtons
import com.campsite1191.cove.R
import com.campsite1191.cove.playback.ui.playerglue.tooltips.ControlButtonPresenterSelector
import com.campsite1191.cove.playback.ui.playerglue.tweaks.PlaybackTransportRowPresenter
import com.campsite1191.cove.ui.modern.common.ColorScheme
import com.campsite1191.cove.playback.ui.other.VideoPlayerGlue
import com.campsite1191.cove.playback.ui.other.VideoPlayerGlue.OnActionClickedListener

/**
 * Player glue of the modern interface: single controls row with modern layouts.
 */
class ModernVideoPlayerGlue(
    context: Context,
    playerAdapter: PlayerAdapter,
    actionListener: OnActionClickedListener,
) : VideoPlayerGlue(context, playerAdapter, actionListener) {
    /**
     * The Compose transport row over this glue's row (see ModernPlaybackFragment): it gets what
     * the row shows beyond the player itself.
     */
    var transportState: TransportState? = null
        set(value) {
            field = value
            value?.quality = qualityInfo.orEmpty()
            value?.segments = seekSegments
            publishPills()
        }

    private var qualityInfo: String? = null
    private var seekSegments: List<SeekBarSegment> = emptyList()
    private var secondaryAdapter: ArrayObjectAdapter? = null
    private var modernActions: List<PlaybackAction> = emptyList()

    /** The pills are a snapshot of the controls row: re-render them whenever its adapter changes. */
    private val pillsObserver = object : ObjectAdapter.DataObserver() {
        override fun onChanged() {
            publishPills()
        }

        override fun onItemRangeChanged(positionStart: Int, itemCount: Int) {
            publishPills()
        }

        override fun onItemRangeInserted(positionStart: Int, itemCount: Int) {
            publishPills()
        }

        override fun onItemRangeRemoved(positionStart: Int, itemCount: Int) {
            publishPills()
        }
    }

    override fun onCreateControlButtonPresenterSelector(): ControlButtonPresenterSelector {
        return ControlButtonPresenterSelector(false)
    }

    override fun onCreateRowPresenter(): PlaybackRowPresenter {
        val presenter = super.onCreateRowPresenter()

        if (presenter is PlaybackTransportRowPresenter) {
            presenter.setLayouts(R.layout.playback_transport_row, R.layout.modern_control_bar)
            val facet = ItemAlignmentFacet()
            val def = ItemAlignmentFacet.ItemAlignmentDef()
            def.setItemAlignmentOffset(context.resources.getDimensionPixelSize(R.dimen.player_suggestions_top))
            def.setItemAlignmentOffsetPercent(0f)
            facet.setAlignmentDefs(arrayOf(def))
            presenter.setFacet(ItemAlignmentFacet::class.java, facet)
            presenter.setProgressColor(ColorScheme.accent(context))
            presenter.setSecondaryProgressColor(ContextCompat.getColor(context, R.color.white_30))
            presenter.setMaxSecondaryControls(Int.MAX_VALUE)
        }

        return presenter
    }

    /**
     * Click an action of the controls row by id (used by the shorts panel).
     * @return false if the action isn't in the row
     */
    fun performAction(actionId: Int): Boolean {
        val action = findAction(actionId) ?: return false
        onActionClicked(action)
        return true
    }

    fun isActionActive(actionId: Int): Boolean {
        val action = findAction(actionId)
        return action != null && PlayerControlButtonPresenterSelector.isActive(action)
    }

    private fun findAction(actionId: Int): Action? {
        val row = getControlsRow() ?: return null

        for (adapter in arrayOf(row.getPrimaryActionsAdapter(), row.getSecondaryActionsAdapter())) {
            if (adapter is ArrayObjectAdapter) {
                for (i in 0 until adapter.size()) {
                    val action = adapter.get(i) as? Action ?: continue
                    if (action.id == actionId.toLong()) {
                        return action
                    }
                }
            }
        }

        return null
    }

    override fun onCreatePrimaryActions(adapter: ArrayObjectAdapter) {
        super.onCreatePrimaryActions(adapter)

        for (i in adapter.size() - 1 downTo 0) {
            val action = adapter.get(i) as Action
            if (!PlayerControlButtonPresenterSelector.isTransport(action)) {
                adapter.removeItems(i, 1)
            }
        }
    }

    override fun onCreateSecondaryActions(adapter: ArrayObjectAdapter) {
        // The app-owned actions are what the Compose pills show; the classic row still gets their bridges
        modernActions = getShownPlaybackActions(PlayerButtons.PLAYER_MODERN)
        adapter.addAll(adapter.size(), getShownActions(PlayerButtons.PLAYER_MODERN))

        if (secondaryAdapter !== adapter) {
            secondaryAdapter?.unregisterObserver(pillsObserver)
            secondaryAdapter = adapter
            adapter.registerObserver(pillsObserver)
        }

        publishPills()
    }

    /** The same actions, icons, labels and order the controls row adapter holds. */
    private fun publishPills() {
        val state = transportState ?: return
        val pills = ArrayList<TransportPill>(modernActions.size)

        for (action in modernActions) {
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
                    group = action.group,
                )
            )
        }

        state.pills = pills
    }

    override fun setQualityInfo(info: String?) {
        super.setQualityInfo(info)
        qualityInfo = info
        transportState?.quality = info ?: ""
    }

    override fun setSeekBarSegments(segments: List<SeekBarSegment>?) {
        super.setSeekBarSegments(segments)
        seekSegments = segments.orEmpty()
        transportState?.segments = seekSegments
    }
}
