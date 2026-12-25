package com.campsite1191.cove.playback.models.manager

import androidx.annotation.Nullable
import androidx.media3.extractor.text.Subtitle
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.playback.autoframerate.VideoFrameRateHint
import com.campsite1191.cove.playback.exoplayer.other.CensoredWords.Range
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import java.io.InputStream

interface PlayerEngine : PlayerConstants {
    fun openSabr(formatInfo: MediaItemFormatInfo)

    /**
     * The streams of the SABR video playing, fetched again before they expire: played on with, without a new source
     *
     * @return whether they were put in use (see ExoPlayerController#refreshSabr)
     */
    fun refreshSabr(formatInfo: MediaItemFormatInfo): Boolean = false

    fun openDash(formatInfo: MediaItemFormatInfo)
    fun openDash(dashManifest: InputStream)
    fun openDashUrl(dashManifestUrl: String)
    fun openHlsUrl(hlsPlaylistUrl: String)
    fun openUrlList(urlList: List<String>)
    fun openMerged(formatInfo: MediaItemFormatInfo, hlsPlaylistUrl: String)
    fun openMerged(dashManifest: InputStream, hlsPlaylistUrl: String)
    val positionMsValue: Long
    fun updatePositionMs(positionMs: Long)

    /**
     * A resume's position: played from the keyframe before it (see ExoPlayerController#setResumePositionMs)
     */
    fun updateResumePositionMs(positionMs: Long) {
        updatePositionMs(positionMs)
    }

    /**
     * A seek to the position would go back on a live stream that can't be rewound: setPositionMs doesn't make it (see
     * ExoPlayerController#isRewindRefused). For a seek the user asked for, to say why nothing moved.
     */
    fun isRewindRefused(positionMs: Long): Boolean = false

    val durationMsValue: Long

    /**
     * Up to where the media is loaded: a seek before it plays at once
     */
    val bufferedPositionMs: Long

    fun updatePlayWhenReady(play: Boolean)
    val playWhenReady: Boolean

    /**
     * Pauses (if playing) and shows the next frame
     */
    fun nextFrame()
    fun isPlaying(): Boolean
    fun isLoading(): Boolean
    val videoFormats: List<FormatItem>

    /**
     * The video has formats in HDR that getVideoFormats leaves out, as the device can't play them in HDR, and none it shows
     */
    fun hasHiddenHdrFormats(): Boolean

    val audioFormats: List<FormatItem>
    val subtitleFormats: List<FormatItem>
    fun applyFormat(option: FormatItem)

    /**
     * Selects the video by the policy ranking (see VideoTrack#compareByPolicy), dropping any pick for this video
     */
    fun selectVideoByPolicy()

    /**
     * Selects the audio by the policy ranking (see AudioTrack#compareByPolicy), dropping any pick for this video
     */
    fun selectAudioByPolicy()

    val videoFormatValue: FormatItem?
    val audioFormat: FormatItem?
    val subtitleFormat: FormatItem?
    fun isEngineInitialized(): Boolean
    fun restartEngine()
    fun reloadPlayback()
    fun blockEngine(block: Boolean)
    fun isEngineBlocked(): Boolean
    fun containsMedia(): Boolean
    fun updateSpeed(speed: Float)
    val speedValue: Float
    fun updatePitch(pitch: Float)
    val pitchValue: Float
    fun updateVolume(volume: Float)
    val volumeValue: Float

    /**
     * Mutes the sound during the ranges of the video that's open. Opening another video drops them.
     */
    fun updateMuteRanges(ranges: List<Range>?)

    /**
     * A second subtitle file shown under the first subtitles (see SecondSubtitles), null for none: one of the video that's open.
     * Kept till another is set.
     */
    fun updateSecondSubtitles(subtitle: Subtitle?)

    fun updateResizeMode(mode: Int)
    fun resizeMode(): Int
    fun updateZoomPercents(percents: Int)
    fun updateAspectRatio(ratio: Float)
    fun updateRotationAngle(angle: Int)
    fun updateVideoFlipEnabled(enabled: Boolean)
    fun updateVideoGravity(gravity: Int)

    /**
     * The frame rate the video surface tells the display it plays at (see VideoFrameRateHint), null for none. Kept for the players
     * created after, till the player is released.
     */
    fun updateVideoFrameRateHint(hint: VideoFrameRateHint?) {
        // NOP
    }
}
