package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import androidx.annotation.Nullable

/**
 * Where a tunneled video decoder is at against the position (see DebugInfoMediaCodecVideoRenderer#getTunneledFrames): it shows the
 * frames itself, so only what it says it showed is known. A picture that stands still while the position moves is told apart by it:
 * frames given ahead and not shown (the decoder found them late and dropped them), or none given.
 */
class TunneledFrames(
    /**
     * The position less the time of the last frame the decoder said it showed: how far behind the picture is, null when it said none
     * since the renderer was enabled
     */
    @JvmField @Nullable val shownBehindMs: Long?,
    /**
     * Since it said so, null when it said none
     */
    @JvmField @Nullable val shownAgoMs: Long?,
    /**
     * The time of the last sample given to the decoder less the position: what it has to show, null when none was given since its
     * codec was flushed (e.g. a seek)
     */
    @JvmField @Nullable val queuedAheadMs: Long?,
    /**
     * The position it was last sent to (a seek, or where the renderer was enabled) less the time of the first sample given to the
     * decoder since: the keyframe before it, how far the decoder had to decode to get there before it showed a frame. Null when none
     * was given since. A start sent to a position that froze and one that didn't are told apart by it (H5B64KBE, Y1D66CNW: 4 of 7
     * froze).
     */
    @JvmField @Nullable val keyframeBehindMs: Long?
) {
    /**
     * As a failure's details: tunneled, tunneledShownBehindMs, tunneledShownAgoMs, tunneledQueuedAheadMs, tunneledKeyframeBehindMs
     */
    fun addTo(failure: PlayerFailure) {
        failure.detail("tunneled", true)
            .detail("tunneledShownBehindMs", shownBehindMs)
            .detail("tunneledShownAgoMs", shownAgoMs)
            .detail("tunneledQueuedAheadMs", queuedAheadMs)
            .detail("tunneledKeyframeBehindMs", keyframeBehindMs)
    }
}
