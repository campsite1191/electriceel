package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers

/**
 * The live position of a live stream: how far behind the end of its window it's played, and when it falls behind it.<br/>
 * One rule for the jump to it (Next and the live indicator itself, clicked: see [VideoStateController]) and the player's live
 * indicator, so the indicator reads "behind" exactly when they would jump.
 */
object LiveEdge {
    private const val OFFICIAL_LIVE_BUFFER_MS = 15_000L // Official app buffer
    private const val LIVE_BUFFER_MS = OFFICIAL_LIVE_BUFFER_MS
    private const val SHORT_LIVE_BUFFER_MS = 0L // Note, on buffer lower than the 60sec you'll notice segment skip

    /**
     * Past the buffer a stream still counts as live: the playback drifts a few seconds behind it (buffering, a short pause)
     */
    private const val BEHIND_MARGIN_MS = 5_000L

    /**
     * How far behind the end of the window a live stream is played
     * @param isBufferDisabled "Disable buffer on streams" (PlayerTweaksData)
     */
    @JvmStatic
    fun getBufferMs(isBufferDisabled: Boolean): Long = if (isBufferDisabled) SHORT_LIVE_BUFFER_MS else LIVE_BUFFER_MS

    /**
     * How far behind the end of the window a live stream counts as behind the live position
     * @param isBufferDisabled "Disable buffer on streams" (PlayerTweaksData)
     */
    @JvmStatic
    fun getThresholdMs(isBufferDisabled: Boolean): Long = getBufferMs(isBufferDisabled) + BEHIND_MARGIN_MS

    /**
     * The position is behind the live one (only meaningful on a live stream)
     * @param durationMs the end of the stream's window
     * @param isBufferDisabled "Disable buffer on streams" (PlayerTweaksData)
     */
    @JvmStatic
    fun isBehind(durationMs: Long, positionMs: Long, isBufferDisabled: Boolean): Boolean =
        durationMs - positionMs > getThresholdMs(isBufferDisabled)

    /**
     * A seek back on a live stream its server plays at one position only (DVR off, a "Station" too: see
     * SabrManifest#isPinnedToLiveEdge). The server answers a seek to any time with that position, so 80 s of rewinds held the picture
     * for 3.8 s and played on from the live edge, ahead of where it was (upstream SmartTube #6597, 2026-12-09): it isn't made (see
     * ExoPlayerController#isRewindRefused). Nor is one to where the playback is, answered the same way (e.g. the seek bar confirmed
     * where it began, the playback paused meanwhile). A seek ahead is, and goes to that position, as a jump to live does.
     *
     * @param positionMs where to
     * @param currentPositionMs where the playback is
     */
    @JvmStatic
    fun isRewindRefused(isPinnedToLiveEdge: Boolean, positionMs: Long, currentPositionMs: Long): Boolean =
        isPinnedToLiveEdge && positionMs <= currentPositionMs
}
