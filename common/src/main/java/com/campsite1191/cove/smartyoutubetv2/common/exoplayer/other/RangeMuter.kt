package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import android.os.Handler
import android.os.Looper
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.PlayerMessage
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.CensoredWords.Range

/**
 * Mutes the sound during the given ranges of the video (see [CensoredWords]).<br></br>
 * The player delivers a message at each start and end when it plays that position, so the ranges are kept at any speed.
 * The messages stay after delivery and come again when a seek back passes them once more.
 * A seek may land inside a range, so the sound is set from the position after each.
 */
class RangeMuter(private val listener: Listener) : PlayerMessage.Target {
    private val handler = Handler(Looper.getMainLooper())
    private val messages = ArrayList<PlayerMessage>()
    private var player: ExoPlayer? = null
    private var ranges: List<Range>? = null
    private var isMuted = false

    fun interface Listener {
        fun onMuteChanged(muted: Boolean)
    }

    fun setPlayer(player: ExoPlayer?) {
        reset()
        this.player = player
    }

    /**
     * Call once the player has the video the ranges are for. Its messages are dropped when another one opens.
     */
    fun setRanges(ranges: List<Range>?) {
        cancelMessages()
        this.ranges = ranges

        val player = player
        if (player != null && ranges != null) {
            for (range in ranges) {
                messages.add(send(player, MSG_MUTE, range.startMs))
                messages.add(send(player, MSG_UNMUTE, range.endMs))
            }
        }

        onSeek()
    }

    /**
     * Call on every position discontinuity
     */
    fun onSeek() {
        val player = player
        setMuted(player != null && isInRange(player.currentPosition))
    }

    /**
     * Forgets the ranges, e.g. when another video opens
     */
    fun reset() {
        setRanges(null)
    }

    override fun handleMessage(messageType: Int, payload: Any?) {
        // Delivered on the main thread. One canceled before then isn't delivered.
        setMuted(messageType == MSG_MUTE)
    }

    private fun send(player: ExoPlayer, type: Int, positionMs: Long): PlayerMessage =
        player.createMessage(this)
            .setType(type)
            .setPosition(positionMs)
            .setLooper(handler.looper)
            .setDeleteAfterDelivery(false)
            .send()

    private fun cancelMessages() {
        for (message in messages) {
            message.cancel()
        }

        messages.clear()
    }

    private fun isInRange(positionMs: Long): Boolean {
        val ranges = ranges ?: return false

        for (range in ranges) {
            if (range.contains(positionMs)) {
                return true
            }
        }

        return false
    }

    private fun setMuted(muted: Boolean) {
        if (isMuted == muted) {
            return
        }

        isMuted = muted
        listener.onMuteChanged(muted)
    }

    private companion object {
        const val MSG_MUTE = 1
        const val MSG_UNMUTE = 2
    }
}
