package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

/**
 * Whether a resume goes back to the keyframe before its position (see ExoPlayerController#setResumePositionMs): only when the decoder
 * would take longer to get to the position than going back costs. Going back flushes the decoder and shows a first frame again:
 * 54-116 ms on a Shield (CX17FXZW), 200-434 ms on an onn 4K Pro (6EZTNXBF). There, with every keyframe 500 ms or more before the
 * position gone back to, a 1080p60 resume whose 58 frames took 320 ms to decode played 282 ms later for it.
 */
object KeyframeResume {
    /**
     * The decoder would take at least this much longer to get to the position, for the resume to go back to the keyframe
     */
    private const val MIN_SAVED_MS = 500L

    /**
     * What a frame decoded only to get to the position takes, till the decoder has shown its own pace: up to 1080p (5.5 ms for
     * 1080p60 VP9 on an onn 4K Pro, 6EZTNXBF), and above it (7.9 ms for 4K60 VP9 on a Shield, AWHPECZK; 9-13 ms for 4K24 AV1 on an onn
     * 4K Pro, F8DMFX2M)
     */
    private const val FRAME_MS = 6f
    private const val LARGE_FRAME_MS = 9f
    private const val LARGE_FRAME_HEIGHT = 1080

    /**
     * Frames decoded, over this long at least, for the decoder's own pace to be gone by. An Amlogic box's AV1 decoder gave its first 14
     * frames of a 1080p25 resume at 4.5 ms each, then 13 ms each: 408 ms was told left, 1.3 s was (NBFFQG45 G1hi8wvhDjk). Its first
     * frames come out together, the ones it had decoded while it was given more.
     */
    private const val MIN_PACED_FRAMES = 15
    private const val MIN_PACED_MS = 20L

    /**
     * A resume not gone back to is asked again once the time it was told left is up, and this much more (see #getRecheckDelayMs): the
     * decoder short of the position then took longer than it was told. At most this many times.
     */
    const val RECHECK_MARGIN_MS = 100L
    const val MAX_RECHECKS = 3

    /**
     * Of a video that doesn't tell its own
     */
    private const val DEFAULT_FRAME_RATE = 30f

    /**
     * What a frame decoded only to get to the position took on this device of late, up to 1080p and above it (see #onReached): the
     * least of the resumes that got there, 0 for none yet. In place of FRAME_MS and LARGE_FRAME_MS till the decoder has shown its pace,
     * for LEARNED_KEEP_MS.
     * MR5Y9GWG: an HKC 720p TV's AVC decoder took 19-21 ms a 1080p frame, and six resumes told "319-393 ms to go" took 1.07-1.45 s,
     * 40-50 % of their starts.
     */
    @Volatile
    private var frameMs = 0f

    @Volatile
    private var largeFrameMs = 0f

    /**
     * A pace learnt is gone by this long from the last resume that told one, then the usual one again till a resume tells it anew (see
     * #getUsualFrameMs). A resume it sends back to its keyframe decodes no frame on the way and tells none, so a pace learnt too slow
     * would stay for the run: the least of the resumes that got there is still the network's when each of them waited for its media
     * (KX3NEPNX's 55 ms a frame would send every resume 10 frames or more past its keyframe back to it).
     */
    private const val LEARNED_KEEP_MS = 10 * 60_000L

    /**
     * When frameMs and largeFrameMs were last told, in the clock's time
     */
    @Volatile
    private var frameAtMs = 0L

    @Volatile
    private var largeFrameAtMs = 0L

    /**
     * Not the device's date, which may be set meanwhile. No Android dependency.
     */
    private var clock: Clock = Clock { System.nanoTime() / 1_000_000 }

    private fun interface Clock {
        fun now(): Long
    }

    /**
     * The decoder got to a position (see DebugInfoMediaCodecVideoRenderer#processOutputBuffer): what its frames on the way took each
     * is its pace on this device, for the next resume's first decision. The least of them: one that waited for its media to load on
     * the way took longer than the decoder did (KX3NEPNX: 29 frames in 1588 ms with the first chunk still loading). Too few frames
     * tell none (see MIN_PACED_FRAMES).
     *
     * @param height of the video, 0 or less when not known
     * @param decodedFrames the frames decoded to get to the position
     * @param decodingMs from the first of them to the position's
     */
    @JvmStatic
    fun onReached(height: Int, decodedFrames: Int, decodingMs: Long) {
        if (decodedFrames < MIN_PACED_FRAMES || decodingMs < MIN_PACED_MS) {
            return
        }

        val frameMs = decodingMs.toFloat() / decodedFrames
        val nowMs = clock.now()

        if (height > LARGE_FRAME_HEIGHT) {
            largeFrameMs = if (isLearned(largeFrameMs, largeFrameAtMs, nowMs)) {
                minOf(largeFrameMs, frameMs)
            } else {
                frameMs
            }
            largeFrameAtMs = nowMs
        } else {
            this.frameMs = if (isLearned(this.frameMs, frameAtMs, nowMs)) {
                minOf(this.frameMs, frameMs)
            } else {
                frameMs
            }
            frameAtMs = nowMs
        }
    }

    /**
     * A pace was told, within LEARNED_KEEP_MS
     */
    private fun isLearned(frameMs: Float, atMs: Long, nowMs: Long): Boolean =
        frameMs > 0 && nowMs - atMs <= LEARNED_KEEP_MS

    /**
     * What a frame decoded only to get to the position takes before the decoder has shown its pace: the device's own when a resume
     * told it within LEARNED_KEEP_MS (see #onReached), the usual one till then and after
     */
    private fun getUsualFrameMs(height: Int): Float {
        val isLarge = height > LARGE_FRAME_HEIGHT
        val learned = if (isLarge) largeFrameMs else frameMs

        return if (isLearned(learned, if (isLarge) largeFrameAtMs else frameAtMs, clock.now())) {
            learned
        } else if (isLarge) {
            LARGE_FRAME_MS
        } else {
            FRAME_MS
        }
    }

    @JvmStatic
    fun resetForTesting() {
        frameMs = 0f
        largeFrameMs = 0f
        frameAtMs = 0
        largeFrameAtMs = 0
    }

    /**
     * @param gapMs from the keyframe to the resume's position
     * @param frameRate of the video, 0 or less when not known
     * @param height of the video, 0 or less when not known
     * @param decodedFrames the frames decoded so far to get to the position (see DebugInfoMediaCodecVideoRenderer#getSkippedToPosition)
     * @param decodingMs since the first of them was decoded
     */
    @JvmStatic
    fun isWorthIt(gapMs: Long, frameRate: Float, height: Int, decodedFrames: Int, decodingMs: Long): Boolean =
        getRemainingMs(gapMs, frameRate, height, decodedFrames, decodingMs) >= MIN_SAVED_MS

    /**
     * When a resume not gone back to is asked again (see MAX_RECHECKS), from now: the remaining time it was told, and a margin
     *
     * @param remainingMs as getRemainingMs told it
     */
    @JvmStatic
    fun getRecheckDelayMs(remainingMs: Long): Long = maxOf(0L, remainingMs) + RECHECK_MARGIN_MS

    /**
     * How long the decoder still takes to get to the position, as far as can be told: at its own pace once it has shown one, at the
     * usual one before (see #getUsualFrameMs)
     */
    @JvmStatic
    fun getRemainingMs(gapMs: Long, frameRate: Float, height: Int, decodedFrames: Int, decodingMs: Long): Long {
        val remainingFrames = maxOf(
            0f,
            gapMs * (if (frameRate > 0) frameRate else DEFAULT_FRAME_RATE) / 1_000 - decodedFrames
        )
        val isPaced = decodedFrames >= MIN_PACED_FRAMES && decodingMs >= MIN_PACED_MS
        val frameMs = if (isPaced) decodingMs.toFloat() / decodedFrames else getUsualFrameMs(height)

        return Math.round(remainingFrames * frameMs).toLong()
    }
}
