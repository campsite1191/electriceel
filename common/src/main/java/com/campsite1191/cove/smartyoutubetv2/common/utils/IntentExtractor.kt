package com.campsite1191.cove.smartyoutubetv2.common.utils

import android.content.Intent
import android.net.Uri
import androidx.annotation.Nullable
import com.campsite1191.cove.sharedutils.helpers.GlobalConstants
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.querystringparser.UrlQueryString
import com.campsite1191.cove.sharedutils.querystringparser.UrlQueryStringFactory
import java.util.regex.Matcher
import java.util.regex.Pattern

class IntentExtractor private constructor() {
    companion object {
        const val INCOGNITO_INTENT = "INCOGNITO_INTENT"
        const val ADD_TO_QUEUE_INTENT = "add_to_queue"
        private const val TAG = "IntentExtractor"

        /**
         * Browser: https://www.youtube.com/results?search_query=twice<br></br>
         * Amazon: youtube://search?query=linkin+park&isVoice=true
         */
        private val SEARCH_KEYS = arrayOf("search_query", "query", "q")
        private const val VIDEO_ID_KEY = "v"
        private const val VIDEO_TIME_KEY = "t"
        private const val VIDEO_ID_LIST_KEY = "video_ids"

        /**
         * https://youtube.com/channel/BLABLA/video
         */
        private const val CHANNEL_KEY = "channel"
        private const val USER_KEY = "user"
        private const val CHANNEL_ALT_KEY = "c"
        private const val USER_URL = "/user/"
        private const val SUBSCRIPTIONS_URL = "https://www.youtube.com/tv#/zylon-surface?c=FEsubscriptions" // last 'resume' param isn't parsed by intent and should be removed
        private const val HISTORY_URL = "https://www.youtube.com/tv#/zylon-surface?c=FEmy_youtube" // last 'resume' param isn't parsed by intent and should be removed
        private const val RECOMMENDED_URL = "https://www.youtube.com/tv#/zylon-surface?c=default" // last 'resume' param isn't parsed by intent and should be removed
        private const val MY_VIDEOS_URL = "https://www.youtube.com/tv#/zylon-surface?c=FEmy_videos" // last 'resume' param isn't parsed by intent and should be removed
        private const val PLAYLIST_KEY = "list"
        private const val VND_SCHEME = "vnd.youtube" // vnd.youtube://8kKDjRmHp0g or vnd.youtube:8kKDjRmHp0g (see extractUri)
        private const val ACTIVATE_PATH_SEGMENT = "activate"
        private val timePattern: Pattern = Pattern.compile("(\\d+)([A-Za-z]{0,2})")
        private val voiceQueryPattern: Pattern = Pattern.compile(":\\{\"query\":\"([^\"]*)\"")

        @JvmStatic
        fun extractVideoId(intent: Intent?): String? {
            if (isEmptyIntent(intent)) {
                return null
            }

            val uri = extractUri(intent) ?: return null

            if (extractVoiceQuery(uri) != null || isSignInUri(uri)) {
                return null
            }

            // Don't Uri directly or you might get UnsupportedOperationException on some urls.
            val parser = parseQuery(uri) ?: return null

            var videoId = parser.get(VIDEO_ID_KEY)

            if (videoId == null) {
                // https://youtube.com/watch_videos?video_ids=xdq_sYfmN6c,xdq_sYfmN6c
                val idList = parser.get(VIDEO_ID_LIST_KEY)

                videoId = if (idList != null) {
                    // temp solution: use one video from the list
                    idList.split(",")[0]
                } else if (VND_SCHEME == uri.scheme) {
                    uri.host
                } else {
                    // Suppose that link type is https://youtu.be/lBeMDqcWTG8
                    uri.lastPathSegment
                }
            }

            if (!isValid(videoId)) {
                return null
            }

            return videoId
        }

        /**
         * Browser: https://www.youtube.com/results?search_query=twice<br></br>
         * Amazon: youtube://search?query=linkin+park&isVoice=true
         */
        @JvmStatic
        fun extractSearchText(intent: Intent?): String? {
            if (isEmptyIntent(intent)) {
                return null
            }

            val voiceQuery = extractVoiceQuery(extractUri(intent) ?: return null)

            if (voiceQuery != null) {
                return voiceQuery
            }

            // Don't Uri directly or you might get UnsupportedOperationException on some urls.
            val parser = try {
                UrlQueryStringFactory.parse(extractUri(intent))
            } catch (e: IllegalArgumentException) {
                // URLDecoder: Illegal hex characters in escape (%) pattern : % T
                e.printStackTrace()
                return null
            }

            for (searchKey in SEARCH_KEYS) {
                val searchText = parser.get(searchKey)

                if (searchText != null) {
                    return searchText
                }
            }

            return null
        }

        /**
         * Data: https://www.youtube.com/channel/UCtDjOV5nk982w35AIdVDuNw
         */
        @JvmStatic
        fun extractChannelId(intent: Intent?): String? {
            if (isEmptyIntent(intent) || isATVChannelUrl(intent)) {
                return null
            }

            // https://youtube.com/channel/BLABLA/video
            // Don't Uri directly or you might get UnsupportedOperationException on some urls.
            val url = extractUri(intent) ?: return null
            val parser = parseQuery(url) ?: return null

            // https://youtube.com/channel/UCIy_mMwdwbC6GkRSm6gqo6Q
            var channelId = parser.get(CHANNEL_KEY)

            if (channelId == null) {
                // https://www.youtube.com/c/IngaMezerya
                channelId = parser.get(CHANNEL_ALT_KEY)

                if (channelId == null) {
                    // https://youtube.com/user/RVLucius
                    channelId = parser.get(USER_KEY)
                }

                if (channelId != null) {
                    channelId = "@$channelId" // add the prefix to quickly distinguish later
                }
            }

            if (channelId == null) {
                // https://www.youtube.com/@IngaMezerya or https://youtu.be/builditbasement
                val lastPathSegment = url.lastPathSegment

                // NOTE: can't distinguish a share video link (https://youtu.be/LpNVf8sczqU) from a non-prefix channel link (https://youtu.be/builditbasement)

                if (Helpers.startsWith(lastPathSegment, "@")) {
                    channelId = lastPathSegment
                } else if (!isValid(lastPathSegment) && parser.get(VIDEO_ID_KEY) == null) {
                    // A tab of the channel: https://www.youtube.com/@LofiGirl/live, .../videos, .../streams. Not a video of it
                    // (https://www.youtube.com/@LofiGirl/shorts/<video id>), which the video's processor opens.
                    channelId = findHandleSegment(url)
                }
            }

            return channelId
        }

        @Nullable
        private fun findHandleSegment(url: Uri): String? {
            val segments = url.pathSegments

            if (segments == null) {
                return null
            }

            for (segment in segments) {
                if (segment != null && segment.length > 1 && segment.startsWith("@")) {
                    return segment
                }
            }

            return null
        }

        /**
         * Data: https://www.youtube.com/playlist?list=RDCLAK5uy_mk6AmqcHgCRhyJuYsQz5CCVdCF4SRGivs
         */
        @JvmStatic
        fun extractPlaylistId(intent: Intent?): String? {
            if (isEmptyIntent(intent)) {
                return null
            }

            val parser = parseQuery(extractUri(intent))

            return parser?.get(PLAYLIST_KEY)
        }

        /**
         * FIX: the link's parameters, null when they can't be decoded. Text that is no link is decoded as a query, and a % in it that
         * isn't an escape (shared text like "100% true") threw IllegalArgumentException (URLDecoder: Illegal hex characters in escape
         * (%) pattern). Only the search's and the channel's processors stood it (see SplashPresenter): the playlist's one, next,
         * crashed the app as it started.
         */
        @Nullable
        private fun parseQuery(@Nullable uri: Uri?): UrlQueryString? {
            return try {
                UrlQueryStringFactory.parse(uri)
            } catch (e: IllegalArgumentException) {
                null
            }
        }

        /**
         * A page to sign in a device with its code: the activation page (https://yt.be/activate, youtube.com/tv/activate), or the app's
         * own sign-in QR code, https://youtube.com/qr/activate/&lt;code&gt; (see YTSignInPresenter). Not a video: its code, e.g.
         * NWF-WSH-NVF, is 11 characters, and was played as one (4Z0TV6X2 #1, #2).
         */
        @JvmStatic
        fun isSignInUrl(intent: Intent?): Boolean {
            return !isEmptyIntent(intent) && isSignInUri(extractUri(intent))
        }

        private fun isSignInUri(@Nullable uri: Uri?): Boolean {
            return uri != null && uri.pathSegments != null && uri.pathSegments.contains(ACTIVATE_PATH_SEGMENT)
        }

        private fun isValid(videoId: String?): Boolean {
            return videoId != null && videoId.length == 11
        }

        @JvmStatic
        fun hasData(intent: Intent?): Boolean {
            return intent != null && extractUri(intent) != null
        }

        /**
         * ATV: Channel icon url
         */
        @JvmStatic
        fun isATVChannelUrl(intent: Intent?): Boolean {
            val uri = if (intent != null) extractUri(intent) else null

            return uri != null && Helpers.startsWithAny(uri.toString(), SUBSCRIPTIONS_URL, HISTORY_URL, RECOMMENDED_URL, MY_VIDEOS_URL)
        }

        /**
         * ATV: Subscriptions icon url
         */
        @JvmStatic
        fun isSubscriptionsUrl(intent: Intent?): Boolean {
            val uri = if (intent != null) extractUri(intent) else null

            return uri != null && Helpers.startsWith(uri.toString(), SUBSCRIPTIONS_URL)
        }

        /**
         * ATV: History icon url
         */
        @JvmStatic
        fun isHistoryUrl(intent: Intent?): Boolean {
            val uri = if (intent != null) extractUri(intent) else null

            return uri != null && Helpers.startsWith(uri.toString(), HISTORY_URL)
        }

        /**
         * ATV: Recommended icon url
         */
        @JvmStatic
        fun isRecommendedUrl(intent: Intent?): Boolean {
            val uri = if (intent != null) extractUri(intent) else null

            return uri != null && Helpers.startsWith(uri.toString(), RECOMMENDED_URL)
        }

        /**
         * ATV: My videos icon url (its videos and its shorts)
         */
        @JvmStatic
        fun isMyVideosUrl(intent: Intent?): Boolean {
            val uri = if (intent != null) extractUri(intent) else null

            return uri != null && Helpers.startsWith(uri.toString(), MY_VIDEOS_URL)
        }

        @JvmStatic
        fun isRootUrl(intent: Intent?): Boolean {
            val uri = if (intent != null) extractUri(intent) else null

            return uri != null && Helpers.endsWithAny(uri.toString(), ".com/", ".com", ".com/launch=remote")
        }

        @JvmStatic
        fun isStartVoiceCommand(intent: Intent?): Boolean {
            val uri = if (intent != null) extractUri(intent) else null

            return uri != null && uri.toString().contains("launch=voice")
        }

        /**
         * Detect Amazon Alexa play command
         */
        @JvmStatic
        fun isInstantPlayCommand(intent: Intent?): Boolean {
            val uri = if (intent != null) extractUri(intent) else null

            return uri != null && uri.toString().contains("method=play")
        }

        @JvmStatic
        fun hasFinishOnEndedFlag(intent: Intent?): Boolean {
            return intent != null && (intent.getBooleanExtra("finish_on_ended", false)
                    || "true" == intent.getStringExtra("finish_on_ended"))
        }

        @JvmStatic
        fun extractVideoTimeMs(intent: Intent?): Long {
            if (isEmptyIntent(intent)) {
                return -1
            }

            val parser = parseQuery(extractUri(intent)) ?: return -1

            val time = parser.get(VIDEO_TIME_KEY)

            val matches = Helpers.findAll(time, timePattern) ?: return -1

            var result = 0L

            for (match in matches) {
                val parsed = parseTimeStr(match)
                if (parsed == -1L) {
                    return -1
                }
                result += parsed
            }

            return result
        }

        @JvmStatic
        fun extractAccountName(intent: Intent?): String? {
            if (intent == null) {
                return null
            }

            return intent.getStringExtra("account_name")
        }

        /**
         * Example: https://www.youtube.com/tv?voice={"youtubeAssistantRequest":{"query":"Russian YouTube",...
         */
        private fun extractVoiceQuery(data: Uri): String? {
            return Helpers.runMultiMatcher(data.toString(), voiceQueryPattern)
        }

        private fun isEmptyIntent(intent: Intent?): Boolean {
            return intent == null || (Intent.ACTION_VIEW != intent.action && Intent.ACTION_SEND != intent.action) || extractUri(intent) == null
        }

        private fun extractUri(intent: Intent?): Uri? {
            if (intent == null) {
                return null
            }

            var uri: Uri? = if (intent.data != null) {
                intent.data
            } else {
                val extraText = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (extraText != null) Uri.parse(extraText) else null
            }

            // vnd.youtube:8kKDjRmHp0g, the form other apps hand YouTube's videos over in (e.g. trailers), has no host. Read as
            // vnd.youtube://8kKDjRmHp0g, its id is the host and its time (?t=) the query, as with that form.
            if (uri != null && VND_SCHEME == uri.scheme && uri.isOpaque) {
                uri = Uri.parse(VND_SCHEME + "://" + uri.encodedSchemeSpecificPart)
            }

            return uri
        }

        private fun parseTimeStr(time: String?): Long {
            if (time == null) {
                return -1
            }

            val matcher: Matcher = timePattern.matcher(time)

            if (!matcher.matches()) {
                return -1
            }

            val strValue = matcher.group(1)
            val unit = matcher.group(2)

            val multiplier: Long = when {
                unit != null && unit.isNotEmpty() -> when (unit.lowercase()) {
                    "s" -> 1_000L
                    "m" -> 60 * 1_000L
                    "h" -> 60 * 60 * 1_000L
                    else -> return -1
                }
                else -> 1_000L // Assume seconds if no unit is present
            }

            return try {
                multiplier * strValue.toLong()
            } catch (e: NumberFormatException) {
                -1
            }
        }

        /**
         * Add the video to the playback queue instead of interrupting what is playing.<br></br>
         * Example: am start -a android.intent.action.VIEW -d 'https://youtu.be/VIDEO_ID' --ez add_to_queue true
         */
        @JvmStatic
        fun isAddToQueueIntent(intent: Intent?): Boolean {
            return intent != null && (intent.getBooleanExtra(ADD_TO_QUEUE_INTENT, false)
                    || "true" == intent.getStringExtra(ADD_TO_QUEUE_INTENT))
        }

        @JvmStatic
        fun isIncognitoIntent(intent: Intent?): Boolean {
            return intent != null && intent.getBooleanExtra(INCOGNITO_INTENT, false)
        }

        @JvmStatic
        fun isATVIntent(intent: Intent?): Boolean {
            return intent != null && intent.getBooleanExtra(GlobalConstants.ATV_INTENT, false)
        }
    }
}
