package com.campsite1191.cove.media.youtubeapi.videoinfo.V2

import com.campsite1191.cove.media.googlecommon.common.helpers.ConnectionErrors
import java.util.Collections
import java.util.LinkedHashMap

/**
 * Why each YouTube client failed to give the formats of a video, in the order they were tried: the app attaches them to the
 * player failures it records. Kept for the last [MAX_VIDEOS] videos.
 */
class ClientAttempts private constructor() {
    /**
     * One client tried for a video
     */
    class Attempt private constructor(
        @JvmField val client: String,
        /**
         * ok, null_response, http_&lt;code&gt;, unplayable, no_regular_formats, no_live_manifest or exception
         */
        @JvmField val result: String,
        /**
         * Of an unplayable one, e.g. LOGIN_REQUIRED
         */
        @JvmField val status: String?,
        /**
         * Of an unplayable one, as the user is shown it
         */
        @JvmField val reason: String?,
        /**
         * Of an exception: its class and message
         */
        @JvmField val error: String?,
        /**
         * Of an unplayable one: only the channel's members watch it (see VideoInfo#isMembersOnly). Found by the offer, which isn't
         * translated, unlike the reason.
         */
        @JvmField val members: Boolean,
        /**
         * Of an unplayable one whose status doesn't say why (OK): the check that judged it so, e.g. post_live_sabr_only (see
         * VideoInfo#getUnplayableCause). Before, it read "unplayable OK" (AWHPECZK: a finished stream taken for a broken one).
         */
        @JvmField val cause: String?,
        /**
         * Of an exception: the request failed on its connection, e.g. "timed out", "refused" (see ConnectionErrors). Null for one that
         * didn't, e.g. an answer that didn't parse. A client that couldn't connect says nothing of the client: every client failed so
         * when the network was down (FARAJV5R #47–#99).
         */
        @JvmField val connectionError: String?,
        /**
         * Of an unplayable one: refused for the viewer's age (see VideoInfo#isAgeGated). Found by a field that isn't translated, unlike
         * the reason, and that a bot check with the same status (LOGIN_REQUIRED) doesn't have.
         */
        @JvmField val ageGated: Boolean
    ) {
        private constructor(client: String, result: String, status: String?, reason: String?, error: String?) :
            this(client, result, status, reason, error, false, null, null, false)

        /**
         * For the timing of the fetch (see FetchStages): the result, with the status and the reason of an unplayable one, e.g.
         * "unplayable LOGIN_REQUIRED: Sign in to confirm you're not a bot", or "unplayable UNPLAYABLE members: Join this channel…" for a
         * members' video (see #members), or "unplayable OK post_live_sabr_only" when the status says nothing (see #cause). The status
         * alone doesn't tell a bot check from an age
         * check or a private video. The reason is in the language YouTube is asked for, so it isn't matched: its first part, cut short.
         */
        fun describe(): String {
            if (connectionError != null) {
                return "$result: $connectionError"
            }

            if (ClientAttempts.RESULT_UNPLAYABLE != result) {
                return result
            }

            var text = if (status != null) "$result $status" else result
            text = if (cause != null) "$text $cause" else text
            text = if (members) "$text ${ClientAttempts.MEMBERS}" else text
            text = if (ageGated) "$text ${ClientAttempts.AGE_GATED}" else text
            val shortReason = ClientAttempts.shortReason(reason)

            return if (shortReason != null) "$text: $shortReason" else text
        }

        companion object {
            @JvmStatic
            fun ok(client: String): Attempt {
                return Attempt(client, ClientAttempts.RESULT_OK, null, null, null)
            }

            @JvmStatic
            fun nullResponse(client: String): Attempt {
                return Attempt(client, ClientAttempts.RESULT_NULL_RESPONSE, null, null, null)
            }

            @JvmStatic
            fun http(client: String, code: Int): Attempt {
                return http(client, code, null)
            }

            /**
             * @param answer how the server answered, in its error (see VideoInfoService#describeErrorAnswer), e.g. "server 9480 ms,
             *               text/html: Sorry... automated queries", null when not known
             */
            @JvmStatic
            fun http(client: String, code: Int, answer: String?): Attempt {
                return Attempt(client, ClientAttempts.RESULT_HTTP_PREFIX + code, null, null, answer)
            }

            @JvmStatic
            fun unplayable(client: String, status: String?, reason: String?): Attempt {
                return unplayable(client, status, reason, false)
            }

            /**
             * @param members only the channel's members watch it (see #members)
             */
            @JvmStatic
            fun unplayable(client: String, status: String?, reason: String?, members: Boolean): Attempt {
                return unplayable(client, status, reason, members, null)
            }

            /**
             * @param cause the check that judged it unplayable when its status doesn't say (see #cause)
             */
            @JvmStatic
            fun unplayable(client: String, status: String?, reason: String?, members: Boolean, cause: String?): Attempt {
                return unplayable(client, status, reason, members, cause, false)
            }

            /**
             * @param ageGated refused for the viewer's age (see #ageGated)
             */
            @JvmStatic
            fun unplayable(client: String, status: String?, reason: String?, members: Boolean, cause: String?, ageGated: Boolean): Attempt {
                return Attempt(client, ClientAttempts.RESULT_UNPLAYABLE, status, reason, null, members, cause, null, ageGated)
            }

            @JvmStatic
            fun noLiveManifest(client: String): Attempt {
                return Attempt(client, ClientAttempts.RESULT_NO_LIVE_MANIFEST, null, null, null)
            }

            @JvmStatic
            fun noRegularFormats(client: String): Attempt {
                return Attempt(client, ClientAttempts.RESULT_NO_REGULAR_FORMATS, null, null, null)
            }

            /**
             * Also of a request that got no response because it couldn't connect (see RetrofitHelper#takeConnectException), which a null
             * answer read as a null_response
             */
            @JvmStatic
            fun exception(client: String, error: Throwable): Attempt {
                return Attempt(client, ClientAttempts.RESULT_EXCEPTION, null, null, error.javaClass.simpleName + ": " + error.message,
                    false, null, ConnectionErrors.describe(error), false)
            }
        }
    }

    /**
     * The formats of a video are fetched
     */
    fun interface Fetch<T> {
        fun fetch(): T
    }

    companion object {
        const val MAX_VIDEOS = 20

        /**
         * Two passes over every client (see VideoInfoService#firstPlayable: the second asks only the ones that gave no answer) and the
         * Innertube one
         */
        const val MAX_ATTEMPTS = 24

        const val RESULT_OK = "ok"
        const val RESULT_NULL_RESPONSE = "null_response"
        const val RESULT_UNPLAYABLE = "unplayable"
        const val RESULT_NO_REGULAR_FORMATS = "no_regular_formats"

        /**
         * A live stream, playable but with nothing to play it from (see VideoInfo#hasNoLiveMedia)
         */
        const val RESULT_NO_LIVE_MANIFEST = "no_live_manifest"
        const val RESULT_EXCEPTION = "exception"
        private const val RESULT_HTTP_PREFIX = "http_"

        /**
         * After the status of an unplayable one only the channel's members watch (see Attempt#describe)
         */
        const val MEMBERS = "members"
        const val AGE_GATED = "age_gated"

        /**
         * Of the reason in an attempt's description (see Attempt#describe)
         */
        const val MAX_REASON_CHARS = 80

        /**
         * Between the reason and the subreason (see ServiceHelper#createInfo)
         */
        private const val REASON_DIVIDER = " \u2022 "

        /**
         * The marks ServiceHelper#createInfo wraps each part in, to keep its direction (see BidiFormatter#unicodeWrap)
         */
        private const val DIRECTION_MARKS = "[\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069]"

        private val sAttempts = object : LinkedHashMap<String, MutableList<Attempt>>() {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MutableList<Attempt>>?): Boolean {
                return size > MAX_VIDEOS
            }
        }

        /**
         * The formats of the video are fetched again: the attempts of the previous fetch are dropped
         */
        @JvmStatic
        fun clear(videoId: String?) {
            if (videoId == null) {
                return
            }

            synchronized(ClientAttempts::class.java) {
                sAttempts.remove(videoId)
            }
        }

        /**
         * Past [MAX_ATTEMPTS] for the video, it isn't kept
         */
        @JvmStatic
        fun record(videoId: String?, attempt: Attempt?) {
            if (videoId == null || attempt == null) {
                return
            }

            synchronized(ClientAttempts::class.java) {
                val attempts = sAttempts.getOrPut(videoId) { ArrayList() }

                if (attempts.size < MAX_ATTEMPTS) {
                    attempts.add(attempt)
                }
            }
        }

        /**
         * The client's attempt when it throws, and the exception is thrown on as it was
         */
        @JvmStatic
        fun <T> recordException(videoId: String?, client: String, fetch: Fetch<T>): T {
            try {
                return fetch.fetch()
            } catch (e: RuntimeException) {
                record(videoId, Attempt.exception(client, e))
                throw e
            }
        }

        /**
         * The reason's first part (the subreason follows it), without the marks that keep its direction, at most MAX_REASON_CHARS long.
         * Null for none.
         */
        @JvmStatic
        fun shortReason(reason: String?): String? {
            if (reason == null) {
                return null
            }

            var text = reason.replace(DIRECTION_MARKS.toRegex(), "")
            val divider = text.indexOf(REASON_DIVIDER)
            text = (if (divider >= 0) text.substring(0, divider) else text).trim()

            if (text.length > MAX_REASON_CHARS) {
                var end = MAX_REASON_CHARS - 1
                // Not between the two halves of a character
                end = if (Character.isHighSurrogate(text[end - 1])) end - 1 else end
                text = text.substring(0, end).trim() + "\u2026"
            }

            return if (text.isEmpty()) null else text
        }

        @JvmStatic
        fun resetForTesting() {
            synchronized(ClientAttempts::class.java) {
                sAttempts.clear()
            }
        }

        /**
         * In the order they were tried. Empty when the video wasn't fetched (or long ago).
         */
        @JvmStatic
        fun get(videoId: String?): List<Attempt> {
            synchronized(ClientAttempts::class.java) {
                val attempts = if (videoId != null) sAttempts[videoId] else null

                return if (attempts != null) Collections.unmodifiableList(ArrayList(attempts)) else Collections.emptyList()
            }
        }
    }
}
