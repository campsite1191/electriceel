package com.campsite1191.cove.playback.exoplayer.renderer

import android.content.Context
import android.os.Handler
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.MediaSource.MediaPeriodId
import androidx.media3.exoplayer.source.SampleStream
import androidx.media3.exoplayer.source.chunk.ChunkSampleStream
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import com.campsite1191.cove.playback.autoframerate.VideoFrameRateHint
import com.campsite1191.cove.playback.exoplayer.ExoUtils
import com.campsite1191.cove.playback.exoplayer.other.KeyframeResume
import java.nio.ByteBuffer
import java.util.Collections

/**
 * The video renderer Media3 builds, with the state the diagnostics read: the frames skipped to a position, the keyframe a resume
 * went back to, what a tunneled decoder showed, and how far ahead the stream is buffered.
 */
open class DebugInfoMediaCodecVideoRenderer : MediaCodecVideoRenderer {
    /**
     * Told, on the playback thread, of the keyframe the decoder started from to reach a position (see #setKeyframeListener)
     */
    fun interface KeyframeListener {
        /**
         * @param keyframeUs its time, as a seek's (the period's)
         * @param positionUs the position it's decoded to, as a seek's
         */
        fun onDecodedFromKeyframe(keyframeUs: Long, positionUs: Long)
    }

    private var keyframeListener: KeyframeListener? = null
    private var isSetOutputSurfaceWorkaroundEnabled = false

    // Read by the main thread
    @Volatile
    private var surfaceFrameRateValue = 0f

    @Volatile
    private var surfaceFrameRateStrategyValue = 0

    @Volatile
    private var isSurfaceFrameRateFailedValue = false

    @Volatile
    private var streamFrameRateValue = 0f

    /**
     * Of the frames decoded only to reach the position (e.g. a resume's, from the keyframe before it), since the renderer was enabled
     * or its position reset: how many, and when the first was ([SystemClock.elapsedRealtime], -1 for none). Read by the main
     * thread at the first frame (see VideoStarts#onFirstFrame).
     */
    @Volatile
    private var skippedToPositionValue = 0

    @Volatile
    private var skipStartMsValue = -1L

    /**
     * A frame at or past the position came out of the decoder since the renderer was enabled or its position reset: it got there (see
     * #hasReachedPosition). Read by the main thread.
     */
    @Volatile
    private var hasReachedPositionValue = false

    // Playback thread, read by the main one
    @Volatile
    private var isTunnelingValue = false
    private var decoderName: String? = null

    // Read by the main thread
    @Volatile
    private var isRenderedCountKnownValue = true

    /**
     * In the renderer's time ([C.TIME_UNSET] for none): the position it was last rendered at, the last sample given to the decoder
     * since its codec was flushed, and the last frame a tunneled decoder said it showed since the renderer was enabled, with when it
     * said so ([SystemClock.elapsedRealtime], -1 for none). Set on the playback thread, read by the main one too (see
     * [#getTunneledFrames]).
     */
    @Volatile
    private var positionUsValue = C.TIME_UNSET

    @Volatile
    private var lastQueuedUs = C.TIME_UNSET

    @Volatile
    private var lastShownUs = C.TIME_UNSET

    @Volatile
    private var lastShownAtMs = -1L

    /**
     * [C.TIME_UNSET] for none: the position it was last sent to (a seek, or where it was enabled), in the renderer's time, and,
     * tunneled, that less the first sample given to the decoder since: how far before it the keyframe the decoder goes from is. Set on
     * the playback thread, the second read by the main one too (see [#getTunneledFrames]).
     */
    private var resetPositionUs = C.TIME_UNSET

    @Volatile
    private var keyframeBehindUs = C.TIME_UNSET

    /**
     * As it was last rendered: how far past the position the video track's samples are loaded (see [#getBufferedAheadUs]). Set
     * on the playback thread, read by the main one.
     */
    @Volatile
    private var bufferedAheadUsValue = C.TIME_UNSET

    /**
     * Of the frame decoded and held for its time (see #processOutputBuffer): how far ahead of the position it was, and when that was
     * ([SystemClock.elapsedRealtime]); [C.TIME_UNSET] for none. Set on the playback thread, read by the main one.
     */
    @Volatile
    private var heldFrameEarlyUs = C.TIME_UNSET

    @Volatile
    private var heldFrameAtMs = -1L

    constructor(builder: MediaCodecVideoRenderer.Builder) : super(builder)

    constructor(
        context: Context,
        mediaCodecSelector: MediaCodecSelector,
        allowedJoiningTimeMs: Long,
        enableDecoderFallback: Boolean,
        eventHandler: Handler?,
        eventListener: VideoRendererEventListener?,
        maxDroppedFramesToNotify: Int
    ) : this(
        MediaCodecVideoRenderer.Builder(context)
            .setMediaCodecSelector(mediaCodecSelector)
            .setAllowedJoiningTimeMs(allowedJoiningTimeMs)
            .setEnableDecoderFallback(enableDecoderFallback)
            .setEventHandler(eventHandler)
            .setEventListener(eventListener)
            .setMaxDroppedFramesToNotify(maxDroppedFramesToNotify)
    )

    override fun getCodecMaxValues(
        codecInfo: MediaCodecInfo,
        format: Format,
        streamFormats: Array<Format>
    ): MediaCodecVideoRenderer.CodecMaxValues {
        ExoUtils.updateVideoDecoderInfo(codecInfo)

        val values = super.getCodecMaxValues(codecInfo, format, streamFormats)
        val min = minInputSize

        // A sample of its type and size was bigger than the input buffer before (see #setMinInputSize): room for it
        if (min == null || min.bytes <= values.inputSize || min.mimeType != format.sampleMimeType ||
            values.width.toLong() * values.height < min.pixels
        ) {
            return values
        }

        return MediaCodecVideoRenderer.CodecMaxValues(values.width, values.height, min.bytes)
    }

    override fun codecNeedsSetOutputSurfaceWorkaround(name: String): Boolean {
        // Null surface error on Android 9 (VERSION.SDK_INT >= 28) and above (appears on background audio playback)
        // Need to be enabled on older version of ExoPlayer (e.g. 2.10.6).
        // It's because there's no tweaks for modern devices.
        return isSetOutputSurfaceWorkaroundEnabled || super.codecNeedsSetOutputSurfaceWorkaround(name)
    }

    /**
     * Null surface error on Android 9 (VERSION.SDK_INT >= 28) and above (appears on background audio playback)<br></br>
     * Need to be enabled on older version of ExoPlayer (e.g. 2.10.6).<br></br>
     * It's because there's no tweaks for modern devices.
     */
    fun enableSetOutputSurfaceWorkaround(enable: Boolean) {
        isSetOutputSurfaceWorkaroundEnabled = enable
    }

    override fun onEnabled(joining: Boolean, mayRenderStartOfStream: Boolean) {
        super.onEnabled(joining, mayRenderStartOfStream)

        isTunnelingValue = getConfiguration().tunneling
        isRenderedCountKnownValue = !isTunnelingValue
        resetSkippedToPosition()
        positionUsValue = C.TIME_UNSET
        lastQueuedUs = C.TIME_UNSET
        heldFrameEarlyUs = C.TIME_UNSET
        lastShownUs = C.TIME_UNSET
        lastShownAtMs = -1
        bufferedAheadUsValue = C.TIME_UNSET
    }

    override fun onStreamChanged(formats: Array<Format>, startPositionUs: Long, offsetUs: Long, mediaPeriodId: MediaPeriodId) {
        super.onStreamChanged(formats, startPositionUs, offsetUs, mediaPeriodId)
        streamFrameRateValue = if (formats.isNotEmpty() && formats[0].frameRate > 0) formats[0].frameRate else 0f
    }

    override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
        positionUsValue = positionUs
        val bufferedUs = streamBufferedUs
        bufferedAheadUsValue =
            if (bufferedUs == C.TIME_UNSET || bufferedUs == C.TIME_END_OF_SOURCE) bufferedUs else bufferedUs - positionUs
        super.render(positionUs, elapsedRealtimeUs)
    }

    /**
     * Where the video track's samples are loaded to, in the renderer's time: [C.TIME_END_OF_SOURCE] to its end, [C.TIME_UNSET]
     * when its stream doesn't tell (a DASH or SABR one does, see ChunkSampleStream). Here, on the playback thread: its stream isn't
     * made to be read on another.
     */
    private val streamBufferedUs: Long get() {
        val stream = getStream()

        if (stream !is ChunkSampleStream<*>) {
            return C.TIME_UNSET
        }

        val bufferedUs = try {
            stream.bufferedPositionUs
        } catch (e: RuntimeException) {
            // Only told: the playback goes on whatever it is
            return C.TIME_UNSET
        }

        return if (bufferedUs == C.TIME_END_OF_SOURCE || bufferedUs == C.TIME_UNSET) bufferedUs else bufferedUs + getStreamOffsetUs()
    }

    // Media3's MediaCodecRenderer has no shouldFeedInput hook: the tunneled feed-ahead limit no longer applies
    // (the queue tracking in onQueueInputBuffer is kept for the keyframe-behind tell).

    override fun onQueueInputBuffer(buffer: DecoderInputBuffer) {
        super.onQueueInputBuffer(buffer)

        if (isTunnelingValue) {
            val queuedUs = lastQueuedUs
            lastQueuedUs = if (queuedUs == C.TIME_UNSET) buffer.timeUs else maxOf(queuedUs, buffer.timeUs)

            // The first since the position was set: the keyframe before it (see BaseRenderer#onPositionReset). The decoder goes from
            // there to the position, and processOutputBuffer, which tells the frames it took, doesn't run in tunneling: 4 of 7 tunneled
            // starts sent to a position froze, and how far each had to decode couldn't be told (H5B64KBE, Y1D66CNW).
            if (keyframeBehindUs == C.TIME_UNSET && resetPositionUs != C.TIME_UNSET) {
                keyframeBehindUs = resetPositionUs - buffer.timeUs
            }
        }
    }

    override fun releaseCodec() {
        try {
            super.releaseCodec()
        } finally {
            // What it was given went with it
            lastQueuedUs = C.TIME_UNSET
            heldFrameEarlyUs = C.TIME_UNSET
        }
    }

    override fun onCodecInitialized(
        name: String,
        configuration: MediaCodecAdapter.Configuration,
        initializedTimestampMs: Long,
        initializationDurationMs: Long
    ) {
        super.onCodecInitialized(name, configuration, initializedTimestampMs, initializationDurationMs)

        decoderName = name
        isRenderedCountKnownValue = !isTunnelingValue || frameReportingDecoders.contains(name)
    }

    override fun onProcessedTunneledBuffer(presentationTimeUs: Long) {
        super.onProcessedTunneledBuffer(presentationTimeUs)
        lastShownUs = presentationTimeUs
        lastShownAtMs = SystemClock.elapsedRealtime()

        // Counted once the decoder has reported a frame past the first: it reports the frames it shows
        if (!isRenderedCountKnownValue && decoderCounters.renderedOutputBufferCount > 1) {
            decoderName?.let { frameReportingDecoders.add(it) }
            isRenderedCountKnownValue = true
        }
    }

    override fun onPositionReset(positionUs: Long, joining: Boolean, sampleStreamIsResetToKeyFrame: Boolean) {
        super.onPositionReset(positionUs, joining, sampleStreamIsResetToKeyFrame)
        resetSkippedToPosition()
        // The codec was flushed: what it was given is gone
        lastQueuedUs = C.TIME_UNSET
        heldFrameEarlyUs = C.TIME_UNSET
        resetPositionUs = positionUs
        keyframeBehindUs = C.TIME_UNSET
    }

    override fun onDisabled() {
        super.onDisabled()
        positionUsValue = C.TIME_UNSET
        lastQueuedUs = C.TIME_UNSET
        heldFrameEarlyUs = C.TIME_UNSET
        resetPositionUs = C.TIME_UNSET
        keyframeBehindUs = C.TIME_UNSET
        bufferedAheadUsValue = C.TIME_UNSET
    }

    override fun processOutputBuffer(
        positionUs: Long,
        elapsedRealtimeUs: Long,
        codec: MediaCodecAdapter?,
        buffer: ByteBuffer?,
        bufferIndex: Int,
        bufferFlags: Int,
        sampleCount: Int,
        bufferPresentationTimeUs: Long,
        isDecodeOnlyBuffer: Boolean,
        isLastBuffer: Boolean,
        format: Format
    ): Boolean {
        // Skipped by the renderer at once: decoded only to get to the position
        if (isDecodeOnlyBuffer && !isLastBuffer) {
            if (skipStartMsValue < 0) {
                skipStartMsValue = SystemClock.elapsedRealtime()
                // The first frame decoded since the position was set: the keyframe before it
                keyframeListener?.let { listener ->
                    val offsetUs = getOutputStreamOffsetUs()
                    listener.onDecodedFromKeyframe(bufferPresentationTimeUs - offsetUs, positionUs - offsetUs)
                }
            }

            skippedToPositionValue++
        } else if (!isDecodeOnlyBuffer) {
            if (!hasReachedPositionValue && skipStartMsValue >= 0) {
                // The decoder's pace to the position, for the next resume's decision
                KeyframeResume.onReached(
                    format.height,
                    skippedToPositionValue,
                    SystemClock.elapsedRealtime() - skipStartMsValue
                )
            }

            hasReachedPositionValue = true
        }

        if (super.processOutputBuffer(
                positionUs, elapsedRealtimeUs, codec, buffer, bufferIndex, bufferFlags, sampleCount, bufferPresentationTimeUs,
                isDecodeOnlyBuffer, isLastBuffer, format
            )
        ) {
            heldFrameEarlyUs = C.TIME_UNSET
            return true
        }

        // Decoded, and held for its time: the picture stays till then (see #getNextFrameDueInMs)
        if (!isDecodeOnlyBuffer) {
            heldFrameEarlyUs = bufferPresentationTimeUs - positionUs
            heldFrameAtMs = SystemClock.elapsedRealtime()
        }

        return false
    }

    /**
     * In how long the frame decoded and held for its time is due, in ms: the picture stands still till then, the stream's own frame
     * spacing, not a freeze. 7ZBXTZ05 #2: a static picture's video, "6 fps" at 21 kbps, put out a frame every 0.2-1 s, and 3 s of one
     * picture were reported as a start freeze. -1 for none held (e.g. a decoder that gave nothing yet), or one due.
     */
    val nextFrameDueInMs: Long get() {
        val earlyUs = heldFrameEarlyUs
        val atMs = heldFrameAtMs

        if (earlyUs == C.TIME_UNSET || atMs < 0) {
            return -1
        }

        val dueInMs = earlyUs / 1_000 - (SystemClock.elapsedRealtime() - atMs)

        return if (dueInMs > 0) dueInMs else -1
    }

    /**
     * Whether the frames rendered are counted (see DecoderCounters#renderedOutputBufferCount). Tunneled frames are counted as the
     * decoder reports them shown (see MediaCodec.OnFrameRenderedListener), which Android doesn't promise for each frame: a decoder
     * that reported only the first leaves the count standing still while the picture moves. Not known till the decoder in use has
     * reported a frame past the first, in this run of the app.
     */
    fun isRenderedCountKnown(): Boolean = isRenderedCountKnownValue

    /**
     * The decoder shows the frames itself, in step with the audio (see Configuration#tunnelingAudioSessionId)
     */
    fun isTunneling(): Boolean = isTunnelingValue

    /**
     * As it was last rendered, how far past the position the video track's samples are loaded, the video's alone (the player's buffered
     * position is the least of its tracks): [C.TIME_END_OF_SOURCE] to its end, [C.TIME_UNSET] when unknown (e.g. HLS, the
     * URL list's). Negative behind it. Of a decoder given nothing for a while, none means it had nothing to take, more that it took
     * nothing (T26RECBZ #1: no input for 2.1 s, 32 s buffered after).
     */
    val bufferedAheadUs: Long get() = bufferedAheadUsValue

    /**
     * E.g. a resume goes back to the keyframe (see ExoPlayerController#setResumePositionMs). Not told in tunneling, where the decoder
     * shows the frames itself.
     */
    fun updateKeyframeListener(listener: KeyframeListener?) {
        keyframeListener = listener
    }

    /**
     * The frames decoded only to reach the position since it was set (e.g. a resume's, from the keyframe before it)
     */
    val skippedToPosition: Int get() = skippedToPositionValue

    /**
     * When the first of them was decoded ([SystemClock.elapsedRealtime]), -1 for none
     */
    val skipStartMs: Long get() = skipStartMsValue

    /**
     * The decoder got to the position it was sent to (e.g. a resume's): a frame there came out of it, and is shown as the playback
     * reaches it, at once for the first one. Going back to the keyframe before it then (see ExoPlayerController#setResumePositionMs)
     * saves nothing.
     */
    fun hasReachedPosition(): Boolean = hasReachedPositionValue

    private fun resetSkippedToPosition() {
        skipStartMsValue = -1
        skippedToPositionValue = 0
        hasReachedPositionValue = false
    }

    val streamFrameRate: Float get() = streamFrameRateValue

    open fun setSurfaceFrameRateHint(hint: VideoFrameRateHint?, failed: Boolean) {
        surfaceFrameRateValue = hint?.frameRate ?: 0f
        surfaceFrameRateStrategyValue = hint?.changeFrameRateStrategy ?: VideoFrameRateHint.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS
        isSurfaceFrameRateFailedValue = failed
    }

    val surfaceFrameRate: Float get() = surfaceFrameRateValue

    val surfaceFrameRateStrategy: Int get() = surfaceFrameRateStrategyValue

    fun isSurfaceFrameRateFailed(): Boolean = isSurfaceFrameRateFailedValue

    companion object {
        /**
         * The tunneled decoders that reported a frame past the first (see #isRenderedCountKnown)
         */
        private val frameReportingDecoders: MutableSet<String> = Collections.synchronizedSet(HashSet())

        /**
         * See #setMinInputSize, null for none. Set on the main thread, read on the playback one.
         */
        @Volatile
        private var minInputSize: MinInputSize? = null

        /**
         * The decoders of the type configured from now on for pictures of the size or bigger take input samples of this size at least (in
         * bytes; a type null for ExoPlayer's own estimate again). ExoPlayer
         * sizes a 4K VP9 or HEVC decoder's input at pixels x 3/8, 3.1 MB (see MediaCodecVideoRenderer#getCodecMaxInputSize), and a sample
         * bigger failed the player, "Buffer too small (3145728 < 3567728)": MZX5291X #67, #126 and E9VB38VG #1 (5.4 MB) were each lowered to
         * 1440p for one big frame of a 4K the box plays (see ErrorFixerController).
         */
        fun setMinInputSize(mimeType: String?, width: Int, height: Int, bytes: Int) {
            minInputSize = if (mimeType != null && width > 0 && height > 0 && bytes > 0) {
                MinInputSize(mimeType, width.toLong() * height, bytes)
            } else {
                null
            }
        }
    }

    /**
     * Of the decoders of the type whose pictures are this many pixels or more (as configured, see #getCodecMaxValues): the others keep
     * ExoPlayer's estimate, a 360p AVC's buffers aren't a 4K VP9's
     */
    private class MinInputSize(val mimeType: String, val pixels: Long, val bytes: Int)
}
