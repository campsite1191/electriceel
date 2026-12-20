package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers

import androidx.annotation.Nullable
import com.liskovsoft.smartyoutubetv2.common.R
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.BasePlayerController
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerUI
import com.liskovsoft.smartyoutubetv2.common.diagnostics.VideoStart
import com.liskovsoft.smartyoutubetv2.common.diagnostics.VideoStarts
import com.liskovsoft.smartyoutubetv2.common.prefs.DebuggingData
import com.liskovsoft.smartyoutubetv2.common.utils.Utils

/**
 * Shows where the time of the start of the video playing went, when the user wants it (Settings → Debugging → Show video starts):
 * with the video's stats, while the bug button is on. A start that doesn't play is shown as it goes, refreshed, so a spinner that
 * spins on shows what it waits for.
 */
class VideoStartController : BasePlayerController(), VideoStarts.Listener {
    /**
     * Of the video playing, once it played (or was given up): none while it starts
     */
    @Nullable
    private var mStart: VideoStart? = null
    private val mRefreshGraph = Runnable { applyGraph() }

    override fun onInit() {
        VideoStarts.init(getContext())
        VideoStarts.setListener(this)
    }

    override fun onStart() {
        mStart = null
        applyGraph()
    }

    override fun onTimed(start: VideoStart?) {
        mStart = start
        applyGraph()
    }

    /**
     * After the player's controller (see PlayerUIController#onDebugInfoClicked): the button is on or off already
     */
    override fun onButtonClicked(buttonId: Int, buttonState: Int) {
        if (buttonId == R.id.action_video_stats) {
            applyGraph()
        }
    }

    override fun onEngineInitialized() {
        applyGraph()
    }

    override fun onEngineReleased() {
        VideoStarts.onEngineReleased()
        hideGraph()
    }

    override fun onViewResumed() {
        VideoStarts.onViewResumed()
        applyGraph()
    }

    override fun onViewPaused() {
        val player = getPlayer()

        // In PIP it plays on, but there's no room for the graph. Under a dialog of the player (e.g. its settings), it wasn't left.
        // Behind another screen, it's left unless it's back in a moment (see VideoStarts#onViewPaused).
        if (player == null || !getAppDialogPresenter().isDialogShown()) {
            VideoStarts.onViewPaused()
        }

        hideGraph()
    }

    override fun onFinish() {
        VideoStarts.abandon(VideoStart.OUTCOME_LEFT)
        hideGraph()
    }

    /**
     * Shown with the stats (the bug button), if the user wants it: the start as it goes, then as it ended
     */
    private fun applyGraph() {
        Utils.removeCallbacks(mRefreshGraph)
        val player = getPlayer() ?: return

        val isWanted = !player.isEmbed() &&
                player.getButtonState(R.id.action_video_stats) == PlayerUI.BUTTON_ON &&
                getContext() != null && DebuggingData.instance(getContext()).isStartGraphShown()
        val start = if (isWanted) (mStart ?: VideoStarts.snapshot()) else null

        player.showStartGraph(start)

        if (start != null && mStart == null) {
            Utils.postDelayed(mRefreshGraph, GRAPH_REFRESH_MS) // it goes on
        }
    }

    private fun hideGraph() {
        Utils.removeCallbacks(mRefreshGraph)
        getPlayer()?.showStartGraph(null)
    }

    companion object {
        /**
         * A start going on is drawn again this often: its bars grow
         */
        private const val GRAPH_REFRESH_MS = 1_000L
    }
}
