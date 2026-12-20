package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.os.SystemClock

import androidx.media3.common.Player

import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

import java.util.ArrayDeque

/**
 * What the player of the video was told and did, the last ones, for a failure: e.g. a stop left it at the end, a play came from
 * the media session (a Bluetooth speaker or a remote's media key) and it stalled there
 */
object PlayerCommands {
    /**
     * The app's own: its controllers, its UI and the remote's keys it handles
     */
    const val SOURCE_APP = "app"

    /**
     * The media session's: a remote's media keys, a Bluetooth device (AVRCP), the system
     */
    const val SOURCE_MEDIA_SESSION = "media_session"

    /**
     * The player itself: its state changed
     */
    internal const val SOURCE_PLAYER = "player"
    internal const val MAX_COMMANDS = 20

    private val sCommands = ArrayDeque<Command>()
    private var sVideoId: String? = null
    private var sLastState = -1

    private class Command(val event: String, val source: String, val sender: String?, val positionMs: Long) {
        val time: Long = SystemClock.elapsedRealtime()

        /**
         * Of a format's: what it changed to, and why, e.g. "lowered 1280x720 avc1 50fps" (see #onFormat). Null for the others.
         */
        var detail: String? = null
    }

    /**
     * Another video: its own commands. The same one again (a reload) goes on with them
     */
    @JvmStatic
    @Synchronized
    fun onNewVideo(videoId: String?) {
        if (Helpers.equals(videoId, sVideoId)) {
            return
        }

        sVideoId = videoId
        sCommands.clear()
        sLastState = -1
    }

    /**
     * Told to play or pause
     */
    @JvmStatic
    fun onPlayWhenReady(playWhenReady: Boolean, source: String, positionMs: Long) {
        onPlayWhenReady(playWhenReady, source, null, positionMs)
    }

    /**
     * Told to play or pause. Kept with the video's play too, failure or not (see Plays): pauses nobody at the remote asked for are
     * what a video "stopping at random" is.
     *
     * @param sender of the media session's: the package of the app that told it (see MediaSessionCompat#getCurrentControllerInfo),
     *               e.g. "android" for the system (HDMI-CEC, a media key it dispatched) or "com.android.bluetooth"; null when not
     *               known, and for the other sources. Six pauses came from the media session about every 64.5 s with nothing to
     *               say from what (QYZPW0FN).
     */
    @JvmStatic
    fun onPlayWhenReady(playWhenReady: Boolean, source: String, sender: String?, positionMs: Long) {
        add(if (playWhenReady) "play" else "pause", source, sender, positionMs)
        Plays.onCommand(playWhenReady, source, sender, positionMs)
    }

    /**
     * Told to go to a position (e.g. a stopped video left at its end)
     */
    @JvmStatic
    fun onSeek(source: String, positionMs: Long) {
        add("seek", source, null, positionMs)
        Plays.onSeek(source, positionMs)
        // What holds the main thread after it (see MainThreadHolds#addDetails)
        MainThreadHolds.onSeek()
    }

    /**
     * Told to go back to a position on a live stream that can't be rewound, and didn't (see ExoPlayerController#isRewindRefused): not
     * a seek, the player was told nothing
     */
    @JvmStatic
    fun onSeekRefused(source: String, positionMs: Long) {
        add("seek_refused", source, null, positionMs)
    }

    /**
     * The user picked the subtitles in the player: its CC button or its subtitle menu (see PlayerUIController). Neither was a command,
     * and a subtitle load error after the user turned them on read as the app's (EQ82C19S).
     *
     * @param isOn a track picked, not "off"
     */
    @JvmStatic
    fun onSubtitles(source: String, isOn: Boolean, positionMs: Long) {
        add(if (isOn) "subtitles" else "subtitles_off", source, null, positionMs)
    }

    /**
     * Told to play other formats: the user's pick in the player's quality menu, or the app's (see FormatAttempts#onSelected, whose
     * reason the next attempt has). A change of formats had no command before it, and read as a fallback or a guess (0HCC641V #1, #2).
     */
    @JvmStatic
    fun onFormat(source: String, positionMs: Long) {
        onFormat(source, null, null, positionMs)
    }

    /**
     * As onFormat, with the format it changed to and why, e.g. "user_selected 1920x1080 avc1 50fps": NNF0PYTN #1, #4 had 7-8 "format app"
     * commands in 1.3 s that couldn't be told apart, a held key re-applying the menu's pick, or the app's.
     *
     * @param reason e.g. FormatAttempts#REASON_USER_SELECTED, REASON_LOWERED
     */
    @JvmStatic
    fun onFormat(source: String, reason: String?, format: FormatItem?, positionMs: Long) {
        val described: String? = if (format == null) null
        else if (format.type == FormatItem.TYPE_AUDIO) PlayerFailure.describeAudio(format) else PlayerFailure.describeVideo(format)
        val detail = if (reason != null && described != null) reason + " " + described else if (reason != null) reason else described
        add("format", source, null, positionMs)

        if (detail != null) {
            setLastDetail(detail)
        }
    }

    /**
     * The user picked the player's network engine (see AppDialogUtil#createNetworkEngineCategory), e.g. "engine:cronet": the engine
     * restart after it and its failures' engineSelected flipping had nothing saying who did it (J7THN2M9: Cronet, OkHttp, Cronet in
     * 6 minutes; D4F2MAZ4, N3DNK9GZ)
     *
     * @param engine e.g. "okhttp" (see Utils#getNetworkEngineId)
     */
    @JvmStatic
    fun onEngine(engine: String, source: String, positionMs: Long) {
        add("engine:" + engine, source, null, positionMs)
    }

    /**
     * How long ago the video was last told to go to a position, -1 for not since it opened: a broken SABR response came 52-786 ms after
     * a seek in 15 of the 16 whose commands were known (V9H5DRS0, AYTTSQJK, FVNAAYZD, RF6HBNNH, F8DMFX2M, 2Q5RK79E, DMQEWB9B,
     * T33S5T0B, CX17FXZW), on Cronet and OkHttp alike
     */
    @JvmStatic
    @Synchronized
    fun getMsSinceSeek(): Long {
        var last: Command? = null

        for (command in sCommands) {
            if ("seek" == command.event) {
                last = command
            }
        }

        return if (last != null) SystemClock.elapsedRealtime() - last.time else -1L
    }

    /**
     * Its state, when it changes (see Player#STATE_IDLE)
     */
    @JvmStatic
    @Synchronized
    fun onState(playbackState: Int, positionMs: Long) {
        if (playbackState == sLastState) {
            return
        }

        sLastState = playbackState
        add(getStateName(playbackState), SOURCE_PLAYER, null, positionMs)
    }

    /**
     * Oldest first, each with how long before now it was. Null with none
     */
    @JvmStatic
    @Synchronized
    fun snapshot(): JSONArray? {
        if (sCommands.isEmpty()) {
            return null
        }

        val now = SystemClock.elapsedRealtime()
        val result = JSONArray()

        try {
            for (command in sCommands) {
                val item = JSONObject()
                item.put("msAgo", now - command.time)
                item.put("event", command.event)
                item.put("source", command.source)

                if (command.sender != null) {
                    item.put("sender", command.sender)
                }

                if (command.detail != null) {
                    item.put("detail", command.detail)
                }

                item.put("positionMs", command.positionMs)
                result.put(item)
            }
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        return result
    }

    @JvmStatic
    @Synchronized
    internal fun resetForTesting() {
        sVideoId = null
        sCommands.clear()
        sLastState = -1
    }

    private fun setLastDetail(detail: String) {
        synchronized(PlayerCommands::class.java) {
            val last = sCommands.peekLast()

            if (last != null) {
                last.detail = detail
            }
        }
    }

    private fun add(event: String, source: String, sender: String?, positionMs: Long) {
        synchronized(PlayerCommands::class.java) {
            if (sCommands.size >= MAX_COMMANDS) {
                sCommands.removeFirst()
            }

            sCommands.addLast(Command(event, source, sender, positionMs))
        }
    }

    private fun getStateName(playbackState: Int): String {
        return when (playbackState) {
            Player.STATE_BUFFERING -> "buffering"
            Player.STATE_READY -> "ready"
            Player.STATE_ENDED -> "ended"
            else -> "idle"
        }
    }
}
