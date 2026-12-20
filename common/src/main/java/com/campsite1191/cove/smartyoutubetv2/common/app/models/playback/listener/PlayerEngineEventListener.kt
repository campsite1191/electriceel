package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.listener

import androidx.media3.exoplayer.ExoPlaybackException
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.PlayerFailure
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.TrackSelectorManager

interface PlayerEngineEventListener {
    fun onPlay()
    fun onPause()
    fun onPlayEnd()
    fun onBuffering()
    fun onSeekEnd()
    fun onSeekPositionChanged(positionMs: Long)
    fun onSpeedChanged(speed: Float)
    fun onSourceChanged(item: Video?)
    fun onVideoLoaded(item: Video?)
    fun onEngineInitialized()
    fun onEngineReleased()
    fun onEngineError(type: Int, rendererIndex: Int, error: Throwable?)

    /**
     * The video's formats were fetched again and their streams swapped in while it played (see SabrSessionRefresher)
     */
    fun onStreamsRefreshed(formatInfo: MediaItemFormatInfo?)

    /**
     * The playback goes wrong without an error (see PlaybackHealth's kinds, e.g. stalls again and again): a fix adds its actions to
     * the failure, recorded after (see ErrorFixerController#onHealthFailure). Nothing by default.
     */
    fun onHealthFailure(kind: String, failure: PlayerFailure) {
        // NOP
    }

    /**
     * A live stream's segments answer 404 on both tracks, and none loaded since, for a while (see LiveSegmentsGone): a fix adds its
     * actions to the 404's failure, recorded after (see ErrorFixerController#onLiveSegmentsGone). Nothing by default.
     */
    fun onLiveSegmentsGone(failure: PlayerFailure) {
        // NOP
    }

    /**
     * A subtitle segment's server refused it or failed (HTTP 429, 500, 502, 503 or 504): ExoPlayer retries it every few seconds till a
     * seek or a pick makes it fatal (EQ82C19S: 219 requests, 5BNBH1NN: 108 and 5 reloads). A fix adds its actions to the failure,
     * recorded after (see ErrorFixerController#onSubtitleLoadError). Nothing by default.
     *
     * @param responseCode the HTTP code
     */
    fun onSubtitleLoadError(failure: PlayerFailure, responseCode: Int) {
        // NOP
    }

    fun onTrackChanged(track: FormatItem?)
    fun onTrackSelected(track: FormatItem?)

    companion object {
        /**
         * The error occurred loading data
         */
        const val ERROR_TYPE_SOURCE = ExoPlaybackException.TYPE_SOURCE

        /**
         * The error occurred in a renderer.
         */
        const val ERROR_TYPE_RENDERER = ExoPlaybackException.TYPE_RENDERER

        /**
         * The error was an unexpected
         */
        const val ERROR_TYPE_UNEXPECTED = ExoPlaybackException.TYPE_UNEXPECTED

        /**
         * The error occurred in a remote component.
         */
        const val ERROR_TYPE_REMOTE = ExoPlaybackException.TYPE_REMOTE

        /**
         * The error was an [OutOfMemoryError]. Media3 has no such ExoPlaybackException type (its types end at returncode remote):
         * kept as a distinct value of this listener's own, unused by the player as the type isn't sent any more.
         */
        const val ERROR_TYPE_OUT_OF_MEMORY = 4
        const val RENDERER_INDEX_UNKNOWN = TrackSelectorManager.RENDERER_INDEX_UNKNOWN
        const val RENDERER_INDEX_VIDEO = TrackSelectorManager.RENDERER_INDEX_VIDEO
        const val RENDERER_INDEX_AUDIO = TrackSelectorManager.RENDERER_INDEX_AUDIO
        const val RENDERER_INDEX_SUBTITLE = TrackSelectorManager.RENDERER_INDEX_SUBTITLE
    }
}
