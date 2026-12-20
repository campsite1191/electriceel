package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import androidx.annotation.Nullable

import com.campsite1191.cove.mediaserviceinterfaces.data.MediaGroup

import com.campsite1191.cove.smartyoutubetv2.common.BuildConfig

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * How long a video took to start, from the user's action to it playing, and where the time went (see VideoStarts): its stages, in
 * ms since the action, nested like the work they time
 */
class VideoStart(
    /**
     * Wall clock, when the user acted
     */
    @JvmField val ts: Long,
    @JvmField val videoId: String,
    @JvmField val trigger: String,
    /**
     * The first video started since the app's process started
     */
    @JvmField val isFirstOfRun: Boolean,
    /**
     * Of the user's action. -1 when not known.
     */
    @JvmField val sinceProcessStartMs: Long,
    @JvmField @Nullable val client: String?,
    @JvmField @Nullable val protocol: String?,
    /**
     * The network engine the player used (see Utils#getEffectiveNetworkEngine), null when not known
     */
    @JvmField @Nullable val engine: String?,
    /**
     * The formats were cached (fetched before, e.g. for the same video)
     */
    @JvmField val isCached: Boolean,
    /**
     * Played, or why not (see OUTCOME_PLAYED)
     */
    @JvmField val outcome: String,
    /**
     * Till it played, or till the outcome (e.g. it was given up)
     */
    @JvmField val totalMs: Long,
    /**
     * In the order they started, an outer one before the ones it holds
     */
    @JvmField val stages: List<Stage>,
    /**
     * Where it started, in ms into the video, at its first frame (e.g. a resume's position). -1 when not known (e.g. no frame).
     */
    @JvmField val positionMs: Long,
    /**
     * The video format it started with, e.g. "3840x2160 vp09 60fps", null when not known
     */
    @JvmField @Nullable val video: String?,
    /**
     * Its bitrate, -1 when not known
     */
    @JvmField val videoBitrateKbps: Int,
    /**
     * Of the run's first start: the warm-ups that began before it ended, the oldest first, empty for none. Null for the other starts.
     */
    @JvmField @Nullable val warmUps: List<WarmUp>?,
    /**
     * Of a start that never played, or played after VideoStarts#STATE_PLAYED_MIN_MS or more: where the device was at then (its memory,
     * see DeviceCapabilities#buildStartState). Null for one that played sooner, or when not known.
     */
    @JvmField @Nullable val state: JSONObject?,
    /**
     * Of a reload (see TRIGGER_RELOAD): why the app loaded the video again, e.g. the kind of failure the error fixer acted on, or one
     * of the REASON_ constants. Null when not told, and for the other triggers.
     */
    @JvmField @Nullable val reason: String?,
    /**
     * Of the run's first start (see #isFirstOfRun): how the process before this one ended and what it did then (see
     * AppExits#describePreviousExit). Null for the other starts, or when not known.
     */
    @JvmField @Nullable val previousExit: JSONObject?
) {
    companion object {
        /**
         * A card, search, a menu (the start isn't one of the others)
         */
        const val TRIGGER_OPEN = "open"

        /**
         * A link from another app, to the app running
         */
        const val TRIGGER_INTENT = "intent"

        /**
         * A link from another app that started the app: the time is from the start of its process
         */
        const val TRIGGER_COLD_INTENT = "cold_intent"

        /**
         * Cast from a phone
         */
        const val TRIGGER_REMOTE = "remote"
        const val TRIGGER_NEXT = "next"
        const val TRIGGER_PREVIOUS = "previous"
        const val TRIGGER_SUGGESTION = "suggestion"

        /**
         * The video before it ended, or couldn't be played
         */
        const val TRIGGER_AUTOPLAY = "autoplay"

        /**
         * Picked from the playback queue in the player
         */
        const val TRIGGER_QUEUE = "queue"

        /**
         * The app loaded the video that played again (see VideoStarts#onReload): the error fixer, its streams expired. Timed from the reload.
         */
        const val TRIGGER_RELOAD = "reload"

        /**
         * Of a reload (see #reason): the user picked a client for the video (see VideoLoaderController#pickClient). Otherwise its reason
         * is the kind of failure the error fixer acted on (see PlayerFailure#KIND_STALL), or another of these.
         */
        const val REASON_PICK_CLIENT = "pick_client"

        /**
         * Of a reload: the streams expired and were fetched again before it played on
         */
        const val REASON_STREAMS_EXPIRED = "streams_expired"

        /**
         * Of a reload: the streams fetched again while it played didn't fit the ones in use
         */
        const val REASON_STREAMS_REFRESH_FAILED = "streams_refresh_failed"

        /**
         * Of a reload or an engine restart: the playback mode plays the video again from its start, and the player couldn't seek there
         * (e.g. an error ended it)
         */
        const val REASON_REPEAT = "repeat"

        /**
         * Of a reload: its client's answer had no captions, and another client's had subtitles, which the player opened it with (see
         * SubtitlesLookupController)
         */
        const val REASON_SUBTITLES_FOUND = "subtitles_found"

        /**
         * It played: a frame was shown and the playback ran
         */
        const val OUTCOME_PLAYED = "played"

        /**
         * Going on, not playing yet: a look at it, not recorded (see VideoStarts#snapshot)
         */
        const val OUTCOME_WAITING = "waiting"

        /**
         * Not playing a minute after the user's action (see VideoStarts#MAX_RECORDED_MS). One that played or was left sooner, past 15 s,
         * is recorded as that (it was given up at 15 s).
         */
        const val OUTCOME_GAVE_UP = "gave_up"

        /**
         * The user left the player before it played
         */
        const val OUTCOME_LEFT = "left"

        /**
         * Another video was started before it played (e.g. the user pressed next)
         */
        const val OUTCOME_REPLACED = "replaced"

        /**
         * Its formats said it can't be played
         */
        const val OUTCOME_UNPLAYABLE = "unplayable"

        /**
         * A live stream or a premiere that hasn't begun: nothing to play yet. It was recorded as unplayable, with no why (6ABPRYGH: one
         * opened from the suggestions).
         */
        const val OUTCOME_UPCOMING = "upcoming"

        /**
         * Ready to play and paused (by the user, or started so) 15 s after the user's action, not played: timed till it was ready. It was
         * recorded as given up, as if it were stuck.
         */
        const val OUTCOME_PAUSED = "paused"

        /**
         * E.g. 0:41, 1:02:05
         */
        @JvmStatic
        fun formatPosition(positionMs: Long): String {
            val seconds = positionMs / 1_000
            val hours = seconds / 3_600

            return if (hours > 0) String.format(Locale.US, "%d:%02d:%02d", hours, seconds / 60 % 60, seconds % 60)
            else String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60)
        }

        /**
         * The kind of a row or a grid a video is in (see MediaGroup's types, VideoGroup#getType), null for none known
         */
        @JvmStatic
        @Nullable
        fun originOf(groupType: Int): String? {
            return when (groupType) {
                MediaGroup.TYPE_HOME -> "home"
                MediaGroup.TYPE_SEARCH -> "search"
                MediaGroup.TYPE_RECOMMENDED -> "recommended"
                MediaGroup.TYPE_HISTORY -> "history"
                MediaGroup.TYPE_SUBSCRIPTIONS -> "subscriptions"
                MediaGroup.TYPE_MUSIC -> "music"
                MediaGroup.TYPE_NEWS -> "news"
                MediaGroup.TYPE_GAMING -> "gaming"
                MediaGroup.TYPE_USER_PLAYLISTS -> "playlists"
                MediaGroup.TYPE_SUGGESTIONS -> "suggestions"
                MediaGroup.TYPE_CHANNEL -> "channel"
                MediaGroup.TYPE_CHANNEL_UPLOADS -> "channel_uploads"
                MediaGroup.TYPE_KIDS_HOME -> "kids_home"
                MediaGroup.TYPE_SHORTS -> "shorts"
                MediaGroup.TYPE_NOTIFICATIONS -> "notifications"
                MediaGroup.TYPE_SPORTS -> "sports"
                MediaGroup.TYPE_MOVIES -> "movies"
                MediaGroup.TYPE_LIVE -> "live"
                MediaGroup.TYPE_MY_VIDEOS -> "my_videos"
                MediaGroup.TYPE_PLAYBACK_QUEUE -> "queue"
                MediaGroup.TYPE_WATCH_LATER -> "watch_later"
                else -> if (groupType >= 0) "other" else null
            }
        }

        @JvmStatic
        internal fun categoryOf(name: String): Category {
            return when (name) {
                VideoStarts.STAGE_APP_START,
                VideoStarts.STAGE_PLAYER_SCREEN,
                VideoStarts.STAGE_ENGINE_RESTART,
                VideoStarts.STAGE_TO_PLAYER,
                VideoStarts.STAGE_OPEN,
                VideoStarts.STAGE_CENSORED_WORDS,
                VideoStarts.STAGE_END_SCREEN,
                VideoStarts.STAGE_MEDIA_SOURCE,
                VideoStarts.STAGE_SOURCE_CHANGED,
                VideoStarts.STAGE_CONTROLLER -> Category.APP
                VideoStarts.STAGE_QUEUE,
                VideoStarts.STAGE_LOADING_HELD,
                VideoStarts.STAGE_SERVER_BACKOFF,
                VideoStarts.STAGE_SERVER_HOLD,
                VideoStarts.STAGE_LIVE_HEAD,
                VideoStarts.STAGE_VIDEO_NOT_READY,
                VideoStarts.STAGE_AUDIO_NOT_READY,
                VideoStarts.STAGE_START_CHECK,
                "lock wait" -> Category.WAIT
                VideoStarts.STAGE_FORMATS -> Category.FORMATS
                "poToken" -> Category.POTOKEN
                "player JS",
                "player JS load",
                "player JS check",
                "player download",
                "V8 start",
                "player preprocess",
                "n-function load",
                "decipher",
                "player load",
                "solve" -> Category.PLAYER_JS
                VideoStarts.STAGE_BUFFERING,
                VideoStarts.STAGE_FIRST_VIDEO_CHUNK,
                VideoStarts.STAGE_FIRST_AUDIO_CHUNK,
                VideoStarts.STAGE_VIDEO_INIT_CHUNK,
                VideoStarts.STAGE_AUDIO_INIT_CHUNK,
                VideoStarts.STAGE_VIDEO_INIT_AGAIN,
                VideoStarts.STAGE_AUDIO_INIT_AGAIN,
                VideoStarts.STAGE_MORE_VIDEO_CHUNKS,
                VideoStarts.STAGE_MORE_AUDIO_CHUNKS -> Category.BUFFER
                VideoStarts.STAGE_VIDEO_DECODER,
                VideoStarts.STAGE_TO_POSITION -> Category.DECODER
                VideoStarts.STAGE_MODE_SWITCH,
                VideoStarts.STAGE_AFR_PAUSE -> Category.MODE_SWITCH
                VideoStarts.STAGE_FIRST_FRAME,
                VideoStarts.STAGE_PROTECTION,
                VideoStarts.STAGE_SEEK,
                VideoStarts.STAGE_PAUSE,
                VideoStarts.STAGE_PLAY,
                VideoStarts.STAGE_LIVE_STATE,
                VideoStarts.STAGE_CLIENT_REASON,
                VideoStarts.STAGE_POSITION_MOVED,
                VideoStarts.STAGE_REUSED,
                VideoStarts.STAGE_RECOVERY,
                VideoStarts.STAGE_RESTART_PUT_OFF,
                VideoStarts.STAGE_DECODER_KEPT,
                "cached",
                "player stand-in" -> Category.MARK
                // The fetch's: each client's attempt, its request, sign-in, the subtitles, the HLS fix…
                else -> Category.NETWORK
            }
        }

        /**
         * E.g. 2026-10-23T07:31:53.013Z
         */
        private fun formatUtc(ms: Long): String {
            val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            format.timeZone = TimeZone.getTimeZone("UTC")

            return format.format(Date(ms))
        }
    }

    /**
     * Of a stage, by the work it times: the graph's colors
     */
    enum class Category {
        /**
         * The app's own work, on the main thread mostly
         */
        APP,

        /**
         * Nothing done but waiting: for a thread, a lock
         */
        WAIT,

        /**
         * The formats fetched: all that's in it
         */
        FORMATS,
        NETWORK,
        POTOKEN,

        /**
         * The player's JavaScript, got and run (the decipher)
         */
        PLAYER_JS,
        BUFFER,
        DECODER,

        /**
         * The display's refresh rate switched to the video's (see AutoFrameRateController)
         */
        MODE_SWITCH,

        /**
         * A moment, not a time: the first frame, formats that were cached, what the server made of the poToken
         */
        MARK
    }

    class Stage(
        @JvmField val name: String,
        @JvmField @Nullable val detail: String?,
        /**
         * 0 for a stage of the start, 1 for one of those's, …
         */
        @JvmField val depth: Int,
        @JvmField val startMs: Long,
        @JvmField val endMs: Long
    ) {
        fun getDurationMs(): Long {
            return endMs - startMs
        }

        fun getCategory(): Category {
            return categoryOf(name)
        }

        @Throws(JSONException::class)
        internal fun toJson(): JSONObject {
            val result = JSONObject()
            result.put("name", name)

            if (detail != null) {
                result.put("detail", detail)
            }

            result.put("depth", depth)
            result.put("startMs", startMs)
            result.put("endMs", endMs)

            return result
        }
    }

    /**
     * A playback warm-up of the run (see FormatInfoWrapper#warmUp in MediaServiceCore): what the run's first video found ready. Its
     * times are in ms since the user's action, before it negative.
     */
    class WarmUp(
        @JvmField val startMs: Long,
        @JvmField val endMs: Long,
        steps: List<WarmUpStep>
    ) {
        @Suppress("UNCHECKED_CAST")
        @JvmField val steps: List<WarmUpStep> = Collections.unmodifiableList(ArrayList(steps)) as List<WarmUpStep>

        companion object {
            /**
             * Of a warm-up or a step still going when the start was recorded
             */
            const val OPEN = Long.MIN_VALUE
        }

        fun isOpen(): Boolean {
            return endMs == OPEN
        }

        @Throws(JSONException::class)
        internal fun toJson(): JSONObject {
            val result = JSONObject()
            result.put("startMs", startMs)

            if (!isOpen()) {
                result.put("endMs", endMs)
            }

            val stepArray = JSONArray()

            for (step in steps) {
                stepArray.put(step.toJson())
            }

            result.put("steps", stepArray)

            return result
        }
    }

    /**
     * E.g. the player data, "ready"
     */
    class WarmUpStep(
        @JvmField val name: String,
        @JvmField val startMs: Long,
        /**
         * [WarmUp.OPEN] for one still going
         */
        @JvmField val endMs: Long,
        /**
         * Null while it runs
         */
        @JvmField @Nullable val result: String?,
        /**
         * What it ran, e.g. of the player data, its player's load: "player JS load (first of run) 19.3 s, player preprocess 12.9 s…".
         * Null for nothing to tell (e.g. the player was loaded already).
         */
        @JvmField @Nullable val detail: String?
    ) {
        constructor(name: String, startMs: Long, endMs: Long, @Nullable result: String?) :
            this(name, startMs, endMs, result, null)

        fun isOpen(): Boolean {
            return endMs == WarmUp.OPEN
        }

        @Throws(JSONException::class)
        internal fun toJson(): JSONObject {
            val result = JSONObject()
            result.put("name", name)
            result.put("startMs", startMs)

            if (!isOpen()) {
                result.put("endMs", endMs)
            }

            if (this.result != null) {
                result.put("result", this.result)
            }

            if (detail != null) {
                result.put("detail", detail)
            }

            return result
        }
    }

    /**
     * One that played
     */
    constructor(ts: Long, videoId: String, trigger: String, isFirstOfRun: Boolean, sinceProcessStartMs: Long, @Nullable client: String?,
                @Nullable protocol: String?, isCached: Boolean, totalMs: Long, stages: List<Stage>) :
        this(ts, videoId, trigger, isFirstOfRun, sinceProcessStartMs, client, protocol, isCached, OUTCOME_PLAYED, totalMs, stages)

    constructor(ts: Long, videoId: String, trigger: String, isFirstOfRun: Boolean, sinceProcessStartMs: Long, @Nullable client: String?,
                @Nullable protocol: String?, isCached: Boolean, outcome: String, totalMs: Long, stages: List<Stage>) :
        this(ts, videoId, trigger, isFirstOfRun, sinceProcessStartMs, client, protocol, null, isCached, outcome, totalMs, stages)

    constructor(ts: Long, videoId: String, trigger: String, isFirstOfRun: Boolean, sinceProcessStartMs: Long, @Nullable client: String?,
                @Nullable protocol: String?, @Nullable engine: String?, isCached: Boolean, outcome: String, totalMs: Long,
                stages: List<Stage>) :
        this(ts, videoId, trigger, isFirstOfRun, sinceProcessStartMs, client, protocol, engine, isCached, outcome, totalMs, stages, -1L,
            null, -1)

    constructor(ts: Long, videoId: String, trigger: String, isFirstOfRun: Boolean, sinceProcessStartMs: Long, @Nullable client: String?,
                @Nullable protocol: String?, @Nullable engine: String?, isCached: Boolean, outcome: String, totalMs: Long,
                stages: List<Stage>, positionMs: Long, @Nullable video: String?, videoBitrateKbps: Int) :
        this(ts, videoId, trigger, isFirstOfRun, sinceProcessStartMs, client, protocol, engine, isCached, outcome, totalMs, stages,
            positionMs, video, videoBitrateKbps, null, null)

    constructor(ts: Long, videoId: String, trigger: String, isFirstOfRun: Boolean, sinceProcessStartMs: Long, @Nullable client: String?,
                @Nullable protocol: String?, @Nullable engine: String?, isCached: Boolean, outcome: String, totalMs: Long,
                stages: List<Stage>, positionMs: Long, @Nullable video: String?, videoBitrateKbps: Int, @Nullable warmUps: List<WarmUp>?,
                @Nullable state: JSONObject?) :
        this(ts, videoId, trigger, isFirstOfRun, sinceProcessStartMs, client, protocol, engine, isCached, outcome, totalMs, stages,
            positionMs, video, videoBitrateKbps, warmUps, state, null)

    constructor(ts: Long, videoId: String, trigger: String, isFirstOfRun: Boolean, sinceProcessStartMs: Long, @Nullable client: String?,
                @Nullable protocol: String?, @Nullable engine: String?, isCached: Boolean, outcome: String, totalMs: Long,
                stages: List<Stage>, positionMs: Long, @Nullable video: String?, videoBitrateKbps: Int, @Nullable warmUps: List<WarmUp>?,
                @Nullable state: JSONObject?, @Nullable reason: String?) :
        this(ts, videoId, trigger, isFirstOfRun, sinceProcessStartMs, client, protocol, engine, isCached, outcome, totalMs, stages,
            positionMs, video, videoBitrateKbps, warmUps, state, reason, null)

    /**
     * Of a start the user opened from a row or a grid: the kind of it, e.g. "home", "search", "subscriptions", "channel", "suggestions"
     * (see #originOf). Null for another start (autoplay, a link), or when not known. YA5NJ51X: whether its videos came from the
     * suggestions, which every /next refusal left empty, or from Home couldn't be told.
     */
    @JvmField
    @Nullable
    var origin: String? = null

    fun isPlayed(): Boolean {
        return OUTCOME_PLAYED == outcome
    }

    /**
     * It got ready to play: played, or paused then (see OUTCOME_PAUSED). Its stages ended by its end.
     */
    fun isReady(): Boolean {
        return isPlayed() || OUTCOME_PAUSED == outcome
    }

    /**
     * E.g. "intent, first of run, TV sabr", "next, TV sabr, gave_up", "open, cached, TV sabr, from 0:41", "reload (stall), WEB sabr"
     */
    fun describe(): String {
        val result = StringBuilder(trigger)

        if (reason != null) {
            result.append(" (").append(reason).append(")")
        }

        if (isFirstOfRun) {
            result.append(", first of run")
        }

        if (isCached) {
            result.append(", cached")
        }

        val source = (client ?: "") + if (protocol != null) " $protocol" else ""

        if (source.trim().isNotEmpty()) {
            result.append(", ").append(source.trim())
        }

        // Going on, it's said by the graph's title
        if (!isPlayed() && OUTCOME_WAITING != outcome) {
            result.append(", ").append(outcome)
        }

        // Not from the start (e.g. a resume): its frames from the keyframe before were decoded first (see VideoStarts#STAGE_TO_POSITION)
        if (positionMs >= 1_000) {
            result.append(", from ").append(formatPosition(positionMs))
        }

        return result.toString()
    }

    fun toJson(): JSONObject {
        val result = JSONObject()

        try {
            result.put("ts", ts)
            result.put("time", formatUtc(ts))
            result.put("videoId", videoId)
            result.put("trigger", trigger)

            if (origin != null) {
                result.put("origin", origin)
            }

            if (reason != null) {
                result.put("reason", reason)
            }
            result.put("firstOfRun", isFirstOfRun)

            if (sinceProcessStartMs >= 0) {
                result.put("sinceProcessStartMs", sinceProcessStartMs)
            }

            if (client != null) {
                result.put("client", client)
            }

            if (protocol != null) {
                result.put("protocol", protocol)
            }

            if (engine != null) {
                result.put("engine", engine)
            }

            // Of the app that recorded it
            if (BuildConfig.BUILD_ID != null) {
                result.put("build", BuildConfig.BUILD_ID)
            }

            result.put("cached", isCached)
            result.put("outcome", outcome)
            result.put("totalMs", totalMs)

            if (positionMs >= 0) {
                result.put("positionMs", positionMs)
            }

            if (video != null) {
                result.put("video", video)
            }

            if (videoBitrateKbps > 0) {
                result.put("videoBitrateKbps", videoBitrateKbps)
            }

            val stageArray = JSONArray()

            for (stage in stages) {
                stageArray.put(stage.toJson())
            }

            result.put("stages", stageArray)

            if (warmUps != null) {
                val warmUpArray = JSONArray()

                for (warmUp in warmUps) {
                    warmUpArray.put(warmUp.toJson())
                }

                result.put("warmUps", warmUpArray)
            }

            if (state != null) {
                result.put("state", state)
            }

            if (previousExit != null) {
                result.put("previousExit", previousExit)
            }
        } catch (e: JSONException) {
            throw IllegalStateException(e)
        }

        return result
    }
}
