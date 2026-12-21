package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager

import androidx.annotation.Nullable
import androidx.media3.extractor.text.Subtitle
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.smartyoutubetv2.common.autoframerate.VideoFrameRateHint
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.CensoredWords.Range
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem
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
    fun getPositionMs(): Long
    fun setPositionMs(positionMs: Long)

    /**
     * A resume's position: played from the keyframe before it (see ExoPlayerController#setResumePositionMs)
     */
    fun setResumePositionMs(positionMs: Long) {
        setPositionMs(positionMs)
    }

    /**
     * A seek to the position would go back on a live stream that can't be rewound: setPositionMs doesn't make it (see
     * ExoPlayerController#isRewindRefused). For a seek the user asked for, to say why nothing moved.
     */
    fun isRewindRefused(positionMs: Long): Boolean = false

    fun getDurationMs(): Long

    /**
     * Up to where the media is loaded: a seek before it plays at once
     */
    fun getBufferedPositionMs(): Long

    fun setPlayWhenReady(play: Boolean)
    fun getPlayWhenReady(): Boolean

    /**
     * Pauses (if playing) and shows the next frame
     */
    fun nextFrame()
    fun isPlaying(): Boolean
    fun isLoading(): Boolean
    fun getVideoFormats(): List<FormatItem>

    /**
     * The video has formats in HDR that getVideoFormats leaves out, as the device can't play them in HDR, and none it shows
     */
    fun hasHiddenHdrFormats(): Boolean

    fun getAudioFormats(): List<FormatItem>
    fun getSubtitleFormats(): List<FormatItem>
    fun setFormat(option: FormatItem)

    /**
     * Selects the video by the policy ranking (see VideoTrack#compareByPolicy), dropping any pick for this video
     */
    fun selectVideoByPolicy()

    /**
     * Selects the audio by the policy ranking (see AudioTrack#compareByPolicy), dropping any pick for this video
     */
    fun selectAudioByPolicy()

    fun getVideoFormat(): FormatItem?
    fun getAudioFormat(): FormatItem?
    fun getSubtitleFormat(): FormatItem?
    fun isEngineInitialized(): Boolean
    fun restartEngine()
    fun reloadPlayback()
    fun blockEngine(block: Boolean)
    fun isEngineBlocked(): Boolean
    fun containsMedia(): Boolean
    fun setSpeed(speed: Float)
    fun getSpeed(): Float
    fun setPitch(pitch: Float)
    fun getPitch(): Float
    fun setVolume(volume: Float)
    fun getVolume(): Float

    /**
     * Mutes the sound during the ranges of the video that's open. Opening another video drops them.
     */
    fun setMuteRanges(ranges: List<@JvmSuppressWildcards Range>?)

    /**
     * A second subtitle file shown under the first subtitles (see SecondSubtitles), null for none: one of the video that's open.
     * Kept till another is set.
     */
    fun setSecondSubtitles(@Nullable subtitle: Subtitle?)

    fun setResizeMode(mode: Int)
    fun getResizeMode(): Int
    fun setZoomPercents(percents: Int)
    fun setAspectRatio(ratio: Float)
    fun setRotationAngle(angle: Int)
    fun setVideoFlipEnabled(enabled: Boolean)
    fun setVideoGravity(gravity: Int)

    /**
     * The frame rate the video surface tells the display it plays at (see VideoFrameRateHint), null for none. Kept for the players
     * created after, till the player is released.
     */
    fun setVideoFrameRateHint(@Nullable hint: VideoFrameRateHint?) {
        // NOP
    }
}
