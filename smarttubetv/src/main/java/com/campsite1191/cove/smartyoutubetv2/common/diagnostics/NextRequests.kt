package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import androidx.annotation.VisibleForTesting

import com.campsite1191.cove.googlecommon.common.helpers.NextExchanges
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils

import org.json.JSONException
import org.json.JSONObject

import java.util.ArrayDeque
import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * YouTube's /next requests (a video's metadata, its comments, its suggestions' continuations, its info cards), each as it went (see
 * NextExchanges), kept with the play they were made for (see Plays#onNextRequest). NBFFQG45 2026-12-10 08:28-08:31: every /next got
 * HTTP 403 after 8-9.7 s while /player answered at once, and the comments panel said there were none; the report had "HTTP 403
 * (www.youtube.com)" of the metadata only, and couldn't say whether the server held the requests, whether a new token was made for
 * them first, nor what the answers said.
 */
object NextRequests {
    /**
     * The server answered 2xx
     */
    const val RESULT_OK = "ok"

    /**
     * The server answered with an error: see code and body
     */
    const val RESULT_HTTP_ERROR = "http_error"

    /**
     * No answer: see error
     */
    const val RESULT_FAILED = "failed"

    /**
     * Dropped before its answer: its load was disposed (another video, the player closed, the panel closed)
     */
    const val RESULT_CANCELLED = "cancelled"

    /**
     * Of a failed answer's body, at most: its text, an HTML page's without its markup. A body like one before it in the play keeps
     * this much (see shortBody).
     */
    const val MAX_BODY_CHARS = 200

    /**
     * Of a body the first of its kind in the play, at most: the whole of a page in place of the answer. PEXG2QKG's "Sorry... automated
     * queries" page (1103 B) was cut at its 200th character, after "See Google Help for more": the rest might have said why.
     */
    const val MAX_WHOLE_BODY_CHARS = 3_000

    /**
     * Pages of one playlist walk come back to back, each asked when the one before answered: one farther from the last is another's
     */
    const val WALK_GAP_MS = 60_000L

    /**
     * Walks kept to tell which one began before a request (see putWalk): one lasts seconds, a request at most its timeouts
     */
    private const val MAX_WALKS = 3
    private val HTML_LINKS = Pattern.compile("(?is)<a\\b[^>]*?\\bhref\\s*=\\s*([\"'])(.*?)\\1[^>]*>")
    private val HTML_SCRIPTS = Pattern.compile("(?is)<(script|style)\\b.*?</\\1\\s*>")
    private val HTML_TAGS = Pattern.compile("(?s)<[^>]*>")
    private val SPACES = Pattern.compile("\\s+")

    /**
     * One /next: each time in ms, -1 for none or not known
     */
    class Request(
        /**
         * When it began, ms since the epoch
         */
        @JvmField val ts: Long,
        /**
         * One of the NextExchanges.PURPOSE_ constants
         */
        @JvmField val purpose: String,
        /**
         * The video it's of, null for a continuation's (comments, suggestions). Not written: the play's is.
         */
        @JvmField val videoId: String?,
        @JvmField val result: String,
    ) {
        @JvmField var ms = -1L
        @JvmField var code = -1
        @JvmField var error: String? = null
        @JvmField var protocol: String? = null
        @JvmField var contentType: String? = null
        @JvmField var bytes = -1L
        @JvmField var reused: Boolean? = null
        @JvmField var dnsMs = -1L
        @JvmField var connectMs = -1L
        @JvmField var tlsMs = -1L
        @JvmField var waitMs = -1L
        @JvmField var headersMs = -1L
        @JvmField var bodyMs = -1L
        @JvmField var unauthorizedMs = -1L
        @JvmField var tokenMs = -1L
        @JvmField var tokenMade = false

        /**
         * Its text, the whole of it up to MAX_WHOLE_BODY_CHARS (see bodyText)
         */
        @JvmField var body: String? = null

        /**
         * Of the last playlist walk begun before it (see onPlaylistWalkPage): the pages the walk asked for, -1 for none since the app
         * started
         */
        @JvmField var walkPages = -1

        /**
         * From that walk's last page to its beginning: 0 when the walk was still going
         */
        @JvmField var sinceWalkMs = -1L

        val isFailure: Boolean
            get() = RESULT_HTTP_ERROR == result || RESULT_FAILED == result
    }

    /**
     * The first suggestions row's pages asked one after another to find the playing video in its playlist (see
     * SuggestionsController#focusAndContinueIfNeeded): up to 21 /next back to back. PEXG2QKG 2026-12-12: none of its 18 metadata
     * /next was refused before its first walk (18 pages in 14 s), 4 of the 14 after it were. Each time in ms since the epoch, as a
     * request's ts.
     */
    private class Walk(val firstTs: Long) {
        var lastTs = firstTs
        var pages = 0
    }

    /**
     * The last walks, the newest last
     */
    private val sWalks = ArrayDeque<Walk>()

    @VisibleForTesting
    @JvmField
    internal var sWallClock: VideoStarts.Clock = VideoStarts.Clock { System.currentTimeMillis() }

    /**
     * A playlist walk asks for a page of the first suggestions row (see Walk)
     *
     * @param isFirst its first page: another walk begins
     */
    @JvmStatic
    fun onPlaylistWalkPage(isFirst: Boolean) {
        val nowTs = sWallClock.now()

        synchronized(sWalks) {
            var walk = sWalks.peekLast()

            if (isFirst || walk == null || nowTs - walk.lastTs > WALK_GAP_MS) {
                walk = Walk(nowTs)
                sWalks.addLast(walk)

                if (sWalks.size > MAX_WALKS) {
                    sWalks.removeFirst()
                }
            }

            val current = walk!!
            current.lastTs = nowTs
            current.pages++
        }
    }

    /**
     * Each /next made from now on is kept with its play (see VideoStarts#init)
     */
    @JvmStatic
    fun init() {
        NextExchanges.setListener { exchange ->
            // Made into text here, on the request's thread: the main thread only keeps it
            val request = from(exchange)
            Utils.post { Plays.onNextRequest(request) }
        }
    }

    @VisibleForTesting
    internal fun from(exchange: NextExchanges.Exchange): Request {
        val request = Request(exchange.ts, exchange.purpose, exchange.videoId, resultOf(exchange))
        request.ms = exchange.ms
        request.code = exchange.code
        request.protocol = exchange.protocol
        request.contentType = exchange.contentType
        request.bytes = exchange.bytes
        request.reused = exchange.isReused
        request.dnsMs = exchange.dnsMs
        request.connectMs = exchange.connectMs
        request.tlsMs = exchange.tlsMs
        request.waitMs = exchange.waitMs
        request.headersMs = exchange.headersMs
        request.bodyMs = exchange.bodyMs
        request.unauthorizedMs = exchange.unauthorizedMs
        request.tokenMs = exchange.tokenMs
        request.tokenMade = exchange.isTokenMade

        // E.g. "timed out (www.youtube.com)": the request's URL is in its message (see RetrofitHelper#getResponse)
        if (RESULT_FAILED == request.result || (RESULT_CANCELLED == request.result && exchange.error != null)) {
            request.error = Scrubber.scrub(ErrorMessages.describe(exchange.error))
        }

        request.body = bodyText(exchange.errorBody, exchange.contentType)
        putWalk(request)

        return request
    }

    /**
     * The last playlist walk begun before the request: its pages, and how long before the request its last page was
     */
    @VisibleForTesting
    internal fun putWalk(request: Request) {
        synchronized(sWalks) {
            val it = sWalks.descendingIterator()

            while (it.hasNext()) {
                val walk = it.next()

                if (walk.firstTs <= request.ts) {
                    request.walkPages = walk.pages
                    request.sinceWalkMs = Math.max(0L, request.ts - walk.lastTs)
                    return
                }
            }
        }
    }

    private fun resultOf(exchange: NextExchanges.Exchange): String {
        if (exchange.isCancelled) {
            return RESULT_CANCELLED
        }

        val code = exchange.code

        if (code in 200..299) {
            return RESULT_OK
        }

        return if (code > 0) RESULT_HTTP_ERROR else RESULT_FAILED
    }

    /**
     * Its text, up to MAX_WHOLE_BODY_CHARS: an HTML page's without its markup, its links' targets in brackets without their queries,
     * its spaces made one. E.g. the server's error ({"error": {"code": 403, "message": …}}), or a page in place of the answer. Taken
     * out before it's cut, so that no address is left in part. Null for none.
     */
    @VisibleForTesting
    internal fun bodyText(body: String?, contentType: String?): String? {
        if (body == null) {
            return null
        }

        var text = body

        if ((contentType != null && contentType.contains("html")) || text.trim().startsWith("<")) {
            text = HTML_TAGS.matcher(withLinkTargets(HTML_SCRIPTS.matcher(text).replaceAll(" "))).replaceAll(" ")
                .replace("&nbsp;", " ").replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&amp;", "&")
        }

        val scrubbed = Scrubber.scrub(SPACES.matcher(text).replaceAll(" ").trim())

        if (scrubbed == null || scrubbed.isEmpty()) {
            return null
        }

        return cut(scrubbed, MAX_WHOLE_BODY_CHARS)
    }

    /**
     * Its first MAX_BODY_CHARS characters: a body like one before it in the play is kept so (see Plays#toJson(NextLog))
     */
    @JvmStatic
    fun shortBody(body: String): String {
        return cut(body, MAX_BODY_CHARS)
    }

    private fun cut(text: String, maxChars: Int): String {
        return if (text.length > maxChars) text.substring(0, maxChars) + "…" else text
    }

    /**
     * Each link's target before its text, e.g. "See [https://support.google.com/websearch/answer/86640] Google Help": a page's help
     * link may say why it came. Without its query, which may carry the request's URL with its key, or the user's address.
     */
    private fun withLinkTargets(html: String): String {
        val matcher = HTML_LINKS.matcher(html)
        val result = StringBuffer()

        while (matcher.find()) {
            var target: String = matcher.group(2).replace("&amp;", "&")
            val queryAt = indexOfAny(target, '?', '#')
            target = (if (queryAt >= 0) target.substring(0, queryAt) else target).trim()
            matcher.appendReplacement(result, Matcher.quoteReplacement(if (target.isEmpty()) " " else " [$target] "))
        }

        matcher.appendTail(result)

        return result.toString()
    }

    private fun indexOfAny(text: String, first: Char, second: Char): Int {
        val firstAt = text.indexOf(first)
        val secondAt = text.indexOf(second)

        return if (firstAt < 0) secondAt else if (secondAt < 0) firstAt else Math.min(firstAt, secondAt)
    }

    /**
     * {"ts", "purpose", "result", "ms", "code", "error", "protocol", "contentType", "bytes", "reused", "dnsMs", "connectMs", "tlsMs",
     * "waitMs", "headersMs", "bodyMs", "unauthorizedMs", "tokenMs", "tokenMade", "body", "walkPages", "sinceWalkMs"}: what isn't known
     * left out
     *
     * @param isWholeBody its body whole, else its start only (see shortBody)
     */
    @JvmName("toJson")
    @JvmStatic
    @Throws(JSONException::class)
    internal fun toJson(request: Request, isWholeBody: Boolean): JSONObject {
        val item = JSONObject()
        item.put("ts", request.ts)
        item.put("purpose", request.purpose)
        item.put("result", request.result)
        putTime(item, "ms", request.ms)

        if (request.code > 0) {
            item.put("code", request.code)
        }

        request.error?.let { item.put("error", it) }
        request.protocol?.let { item.put("protocol", it) }
        request.contentType?.let { item.put("contentType", it) }

        putTime(item, "bytes", request.bytes)

        request.reused?.let { item.put("reused", it) }

        putTime(item, "dnsMs", request.dnsMs)
        putTime(item, "connectMs", request.connectMs)
        putTime(item, "tlsMs", request.tlsMs)
        putTime(item, "waitMs", request.waitMs)
        putTime(item, "headersMs", request.headersMs)
        putTime(item, "bodyMs", request.bodyMs)

        if (request.unauthorizedMs >= 0) {
            item.put("unauthorizedMs", request.unauthorizedMs)
            putTime(item, "tokenMs", request.tokenMs)
            item.put("tokenMade", request.tokenMade)
        }

        request.body?.let { item.put("body", if (isWholeBody) it else shortBody(it)) }

        if (request.walkPages > 0) {
            item.put("walkPages", request.walkPages)
            item.put("sinceWalkMs", request.sinceWalkMs)
        }

        return item
    }

    @Throws(JSONException::class)
    private fun putTime(item: JSONObject, name: String, value: Long) {
        if (value >= 0) {
            item.put(name, value)
        }
    }

    @VisibleForTesting
    internal fun resetForTesting() {
        synchronized(sWalks) {
            sWalks.clear()
        }

        sWallClock = VideoStarts.Clock { System.currentTimeMillis() }
    }
}
