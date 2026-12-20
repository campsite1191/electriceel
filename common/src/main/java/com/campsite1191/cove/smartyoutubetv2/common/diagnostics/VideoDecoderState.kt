package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import androidx.annotation.Nullable

/**
 * The player's video decoder as its health was last sampled (see ExoPlayerController#checkHealth, every 2 s or closer), for the failures
 * recorded where the renderer isn't at hand (e.g. a long stall's, see ErrorFixerController#onLongBuffering) and the fixes that depend on
 * it. Main thread.
 */
object VideoDecoderState {
    private var sIsSampled = false

    /**
     * -1 when unknown, e.g. a tunneled decoder that doesn't report each frame it shows
     */
    private var sInputBuffers = -1L
    private var sRenderedFrames = -1L
    private var sIsTunneling = false
    @Nullable
    private var sTunneledFrames: TunneledFrames? = null

    /**
     * @param tunneledFrames null when it isn't tunneled
     */
    @JvmStatic
    fun onSample(inputBuffers: Long, renderedFrames: Long, isTunneling: Boolean, @Nullable tunneledFrames: TunneledFrames?) {
        sIsSampled = true
        sInputBuffers = inputBuffers
        sRenderedFrames = renderedFrames
        sIsTunneling = isTunneling
        sTunneledFrames = tunneledFrames
    }

    /**
     * The player was released: what's known is of no decoder in use
     */
    @JvmStatic
    fun reset() {
        sIsSampled = false
        sInputBuffers = -1
        sRenderedFrames = -1
        sIsTunneling = false
        sTunneledFrames = null
    }

    /**
     * The decoder shows the frames itself, in step with the audio (see DebugInfoMediaCodecVideoRenderer#isTunneling)
     */
    @JvmStatic
    fun isTunneling(): Boolean {
        return sIsTunneling
    }

    /**
     * The frames the decoder showed are counted (see DebugInfoMediaCodecVideoRenderer#isRenderedCountKnown). Not a tunneled decoder's
     * that has reported no frame past its first in this run, or none at all (its callback isn't promised for each frame): it tells
     * none whatever it shows.
     */
    @JvmStatic
    fun isRenderedCountKnown(): Boolean {
        return sIsSampled && sRenderedFrames >= 0
    }

    /**
     * As a failure's details: videoInputBuffers and videoRenderedFrames (null when unknown), and a tunneled decoder's (see
     * #addTunnelingDetails). None when nothing was sampled.
     */
    @JvmStatic
    fun addDetails(failure: PlayerFailure) {
        if (!sIsSampled) {
            return
        }

        failure.detail("videoInputBuffers", if (sInputBuffers >= 0) sInputBuffers else null)
            .detail("videoRenderedFrames", if (sRenderedFrames >= 0) sRenderedFrames else null)
        addTunnelingDetails(failure)
    }

    /**
     * Where a tunneled decoder is at against the position (see TunneledFrames#addTo), none when it isn't tunneled
     */
    @JvmStatic
    fun addTunnelingDetails(failure: PlayerFailure) {
        val frames = sTunneledFrames

        if (sIsTunneling && frames != null) {
            frames.addTo(failure)
        }
    }
}
