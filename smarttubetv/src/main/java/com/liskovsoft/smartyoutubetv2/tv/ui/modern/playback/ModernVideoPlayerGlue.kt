package com.liskovsoft.smartyoutubetv2.tv.ui.modern.playback

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.leanback.media.PlayerAdapter
import androidx.leanback.widget.Action
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.ItemAlignmentFacet
import androidx.leanback.widget.PlaybackRowPresenter
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerButtons
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tooltips.ControlButtonPresenterSelector
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.PlaybackTransportRowPresenter
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.VideoPlayerGlue
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.VideoPlayerGlue.OnActionClickedListener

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
    var transportState: ModernTransportState? = null
        set(value) {
            field = value
            value?.quality = qualityInfo.orEmpty()
            value?.segments = seekSegments
        }

    private var qualityInfo: String? = null
    private var seekSegments: List<SeekBarSegment> = emptyList()

    override fun onCreateControlButtonPresenterSelector(): ControlButtonPresenterSelector {
        return ModernControlButtonPresenterSelector(false)
    }

    override fun onCreateRowPresenter(): PlaybackRowPresenter {
        val presenter = super.onCreateRowPresenter()

        if (presenter is PlaybackTransportRowPresenter) {
            presenter.setLayouts(R.layout.modern_playback_transport_row, R.layout.modern_control_bar)
            val facet = ItemAlignmentFacet()
            val def = ItemAlignmentFacet.ItemAlignmentDef()
            def.setItemAlignmentOffset(context.resources.getDimensionPixelSize(R.dimen.modern_player_suggestions_top))
            def.setItemAlignmentOffsetPercent(0f)
            facet.setAlignmentDefs(arrayOf(def))
            presenter.setFacet(ItemAlignmentFacet::class.java, facet)
            presenter.setProgressColor(ModernColorScheme.accent(context))
            presenter.setSecondaryProgressColor(ContextCompat.getColor(context, R.color.modern_white_30))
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
        return action != null && ModernControlButtonPresenterSelector.isActive(action)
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
            if (!ModernControlButtonPresenterSelector.isTransport(action)) {
                adapter.removeItems(i, 1)
            }
        }
    }

    override fun onCreateSecondaryActions(adapter: ArrayObjectAdapter) {
        adapter.addAll(adapter.size(), getShownActions(PlayerButtons.PLAYER_MODERN))
    }

    override fun setQualityInfo(info: String?) {
        super.setQualityInfo(info)
        qualityInfo = info
        transportState?.quality = info.orEmpty()
    }

    override fun setSeekBarSegments(segments: List<SeekBarSegment>?) {
        super.setSeekBarSegments(segments)
        seekSegments = segments.orEmpty()
        transportState?.segments = seekSegments
    }
}
