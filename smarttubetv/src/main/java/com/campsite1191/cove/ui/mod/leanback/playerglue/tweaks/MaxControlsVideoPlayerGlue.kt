package com.campsite1191.cove.ui.mod.leanback.playerglue.tweaks

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import androidx.annotation.Nullable
import androidx.leanback.media.PlayerAdapter
import androidx.leanback.widget.AbstractDetailsDescriptionPresenter
import androidx.leanback.widget.PlaybackControlsRow
import androidx.leanback.widget.PlaybackRowPresenter
import androidx.leanback.widget.RowPresenter
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers.LiveEdge
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.controller.PlayerView
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.TrackSelectorUtil
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerTweaksData
import com.campsite1191.cove.ui.mod.leanback.playerglue.framedrops.PlaybackBaseControlGlue
import com.campsite1191.cove.ui.mod.leanback.playerglue.framedrops.PlaybackTransportControlGlue
import com.campsite1191.cove.ui.mod.leanback.playerglue.tweaks.PlaybackTransportRowPresenter.LiveClickListener
import com.campsite1191.cove.ui.mod.leanback.playerglue.tweaks.PlaybackTransportRowPresenter.SeekUiListener
import com.campsite1191.cove.ui.mod.leanback.playerglue.tweaks.PlaybackTransportRowPresenter.TopEdgeFocusListener
import com.campsite1191.cove.ui.mod.leanback.playerglue.tweaks.PlaybackTransportRowPresenter.ViewHolder
import com.campsite1191.cove.ui.playback.mod.surface.SurfacePlaybackFragmentGlueHost
import java.lang.ref.WeakReference

abstract class MaxControlsVideoPlayerGlue<T : PlayerAdapter>(
    context: Context,
    impl: T
) : PlaybackTransportControlGlue<T>(context, impl), TopEdgeFocusListener, SeekUiListener, LiveClickListener, PlayerView {
    private val pausedLiveStateUpdater = Runnable { updatePausedLiveState() }
    private var qualityInfo: String? = null
    private var video: Video? = null
    private var framePositionMs = -1L
    private var transportViewHolder: WeakReference<ViewHolder>? = null
    private var descriptionViewHolder: WeakReference<AbstractDetailsDescriptionPresenter.ViewHolder>? = null

    override fun onCreateRowPresenter(): PlaybackRowPresenter {
        val detailsPresenter: AbstractDetailsDescriptionPresenter =
            object : AbstractDetailsDescriptionPresenter() {
                override fun onBindDescription(viewHolder: ViewHolder, obj: Any?) {
                    descriptionViewHolder = WeakReference(viewHolder)

                    fixClippedTitle(viewHolder)
                    //fixOverlappedTitle(viewHolder);
                    fixThumbOverlapping(viewHolder)

                    val glue = obj as PlaybackBaseControlGlue<*>
                    viewHolder.title.text = glue.title
                    viewHolder.subtitle.text = glue.subtitle
                    // MOD: add extra title line
                    //viewHolder.getBody().setText(glue.getBody());
                }

                private fun fixOverlappedTitle(viewHolder: ViewHolder) {
                    // Fix overlapped title on big size fonts
                    val titleLineSpacing = Helpers.getField(viewHolder, "mTitleLineSpacing") as Int?
                    if (titleLineSpacing != null) {
                        Helpers.setField(viewHolder, "mTitleLineSpacing", titleLineSpacing * 1.2)
                    }
                }

                private fun fixClippedTitle(viewHolder: ViewHolder) {
                    // Fix clipped title on videos with embedded icons
                    Helpers.setField(viewHolder, "mTitleMargin", 0)
                }

                /**
                 * MOD: Also fixes cropped title, subtitle, body
                 */
                private fun fixThumbOverlapping(viewHolder: ViewHolder) {
                    val textParam = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f
                    )

                    viewHolder.title.layoutParams = textParam
                    viewHolder.subtitle.layoutParams = textParam
                    viewHolder.body.layoutParams = textParam
                }
            }

        val rowPresenter: PlaybackTransportRowPresenter = object : PlaybackTransportRowPresenter() {
            override fun onBindRowViewHolder(vh: RowPresenter.ViewHolder, item: Any?) {
                super.onBindRowViewHolder(vh, item)
                vh.setOnKeyListener(this@MaxControlsVideoPlayerGlue)

                val viewHolder = vh as ViewHolder
                transportViewHolder = WeakReference(viewHolder)

                viewHolder.setTopEdgeFocusListener(this@MaxControlsVideoPlayerGlue)
                viewHolder.setSeekUiListener(this@MaxControlsVideoPlayerGlue)
                viewHolder.setLiveClickListener(this@MaxControlsVideoPlayerGlue)
                viewHolder.setQualityInfo(qualityInfo)
                viewHolder.setPlayerPlaying(isPlaying())
                viewHolder.setLiveState(liveState)
                // Don't uncomment
                // Reset to defaults
                //viewHolder.setSeekPreviewTitle(null);
                // Don't uncomment
                //viewHolder.setSeekBarSegments(null);
            }

            override fun onUnbindRowViewHolder(vh: RowPresenter.ViewHolder) {
                super.onUnbindRowViewHolder(vh)
                vh.setOnKeyListener(null)
            }
        }
        rowPresenter.setDescriptionPresenter(detailsPresenter)
        return rowPresenter
    }

    override fun setQualityInfo(info: String?) {
        qualityInfo = info

        transportViewHolder?.get()?.setQualityInfo(info)
    }

    override fun setVideo(video: Video?) {
        this.video = video
        updateLiveState()
    }

    override fun getVideoSurfaceView(): View? {
        return if (host is SurfacePlaybackFragmentGlueHost) (host as SurfacePlaybackFragmentGlueHost).getSurfaceView() else null
    }

    override fun onVideoFormatChanged(@Nullable format: FormatItem?) {
        if (host !is SurfacePlaybackFragmentGlueHost) {
            return
        }

        val track = format
        val isHdr = track != null && track.getTrack() != null
                && TrackSelectorUtil.getHdrTier(track.getTrack()!!.format) > 0

        (host as SurfacePlaybackFragmentGlueHost).setHdrPlayback(isHdr)
    }

    override fun setFramePositionMs(positionMs: Long) {
        framePositionMs = positionMs
        onUpdateProgress()
    }

    /**
     * MOD: after frame stepping, the frame on screen is ahead of the player's own position
     */
    override fun getCurrentPosition(): Long {
        return if (framePositionMs != -1L) framePositionMs else super.getCurrentPosition()
    }

    override fun play() {
        super.play()

        transportViewHolder?.get()?.setPlay(true)
    }

    override fun pause() {
        super.pause()

        transportViewHolder?.get()?.setPlay(false)
    }

    override fun onPlayStateChanged() {
        super.onPlayStateChanged()

        transportViewHolder?.get()?.setPlayerPlaying(isPlaying())

        updatePausedLiveState()
    }

    override fun onUpdateControlsVisibility() {
        super.onUpdateControlsVisibility()

        if (isControlsVisible()) {
            updateLiveEndingTime()
            updateLiveState()
        }

        updatePausedLiveState()
    }

    override fun onUpdateProgress() {
        super.onUpdateProgress()

        if (isControlsVisible()) {
            updateLiveEndingTime()
            updateLiveState()
        }
    }

    fun setSeekPreviewTitle(title: String?) {
        // the chapter title when show seeking ui
        transportViewHolder?.get()?.setSeekPreviewTitle(title)
        // the chapter title when show full ui
        val descriptionHolder = descriptionViewHolder?.get()
        if (descriptionHolder != null) {
            descriptionHolder.body.text = title
            descriptionHolder.body.visibility = if (title != null) View.VISIBLE else View.GONE
        }
    }

    open fun setSeekBarSegments(segments: List<SeekBarSegment>?) {
        transportViewHolder?.get()?.setSeekBarSegments(segments)
    }

    private fun updateLiveEndingTime() {
        val video = video ?: return

        val liveDurationMs = video.getLiveDurationMs()

        if (liveDurationMs == 0L) {
            return
        }

        val controlsRow = controlsRow ?: return
        val playerAdapter = playerAdapter ?: return

        // Apply duration on videos with uncommon length.
        if (playerAdapter.duration > Video.MAX_LIVE_DURATION_MS) {
            controlsRow.duration = if (playerAdapter.isPrepared) liveDurationMs else -1
        }
    }

    private fun updateLiveState() {
        transportViewHolder?.get()?.setLiveState(liveState)
    }

    /**
     * Paused, a live stream falls behind with no progress updates (they stop with the playback): the live indicator is checked
     * every second until the playback resumes or the controls leave the screen
     */
    private fun updatePausedLiveState() {
        val viewHolder = transportViewHolder?.get() ?: return

        viewHolder.view.removeCallbacks(pausedLiveStateUpdater)
        val video = video

        if (isPlaying() || !isControlsVisible() || video == null || !video.isLive || video.isLiveEnd
            || !viewHolder.view.isAttachedToWindow
        ) {
            return
        }

        updateLiveEndingTime()
        updateLiveState()

        viewHolder.view.postDelayed(pausedLiveStateUpdater, PAUSED_LIVE_STATE_UPDATE_MS)
    }

    /**
     * Behind the live position by the duration and position the time labels show (see updateLiveEndingTime): the same as the
     * player's (see PlaybackFragment#getDurationMs), so behind exactly when Next jumps to the live position
     */
    private val liveState: Int
        get() {
            val video = video
            if (video == null || !video.isLive || video.isLiveEnd) {
                return PlaybackTransportRowPresenter.LIVE_NONE
            }

            val controlsRow = controlsRow ?: return PlaybackTransportRowPresenter.LIVE_AT_EDGE

            val isBehind = LiveEdge.isBehind(
                controlsRow.duration, controlsRow.currentPosition,
                PlayerTweaksData.instance(context).isBufferOnStreamsDisabled
            )

            return if (isBehind) PlaybackTransportRowPresenter.LIVE_BEHIND else PlaybackTransportRowPresenter.LIVE_AT_EDGE
        }

    /**
     * The seek bar and its preview alone: the rest of the controls left while the arrows seek (see ViewHolder#isSeekUiShown)
     */
    fun isSeekUiShown(): Boolean {
        val viewHolder = transportViewHolder?.get()
        return viewHolder != null && viewHolder.isSeekUiShown()
    }

    abstract override fun onTopEdgeFocused(): Unit

    abstract override fun onSeekUiChanged()

    abstract override fun onLiveClicked()

    private companion object {
        private const val PAUSED_LIVE_STATE_UPDATE_MS = 1_000L
    }
}
