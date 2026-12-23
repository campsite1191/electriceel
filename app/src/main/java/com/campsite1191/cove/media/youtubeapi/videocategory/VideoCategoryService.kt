package com.campsite1191.cove.media.youtubeapi.videocategory

import android.util.Log
import com.campsite1191.cove.media.googleapi.youtubedata3.YouTubeDataApi
import com.campsite1191.cove.media.googleapi.youtubedata3.data.SnippetResponse
import com.campsite1191.cove.media.googleapi.youtubedata3.data.SnippetWrapper
import com.campsite1191.cove.media.googleapi.youtubedata3.data.getCategoryId
import com.campsite1191.cove.media.googleapi.youtubedata3.data.getChannelTitle
import com.campsite1191.cove.media.googleapi.youtubedata3.data.getChannelUrl
import com.campsite1191.cove.media.googleapi.youtubedata3.data.getPublishedAt
import com.campsite1191.cove.media.googleapi.youtubedata3.data.getTitle
import com.campsite1191.cove.media.googleapi.youtubedata3.data.getTopics
import com.campsite1191.cove.media.googleapi.youtubedata3.data.getViewCount
import com.campsite1191.cove.media.googlecommon.common.helpers.ConnectionErrors
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.VideoCategory
import com.campsite1191.cove.media.mediaserviceinterfaces.data.VideoChannel
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.QueryBuilder
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.media.youtubeapi.videocategory.VideoCategoryResult.PlayerMicroformatRenderer
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import retrofit2.Call

/**
 * The categories of videos (e.g. "Music") and, with the user's own Data API key, their topics.
 * The same sources give the publish dates (e.g. of the shorts, whose cards come without).
 * Only the player tells the live streams that ended (e.g. on the History cards, which come without the date that says it).
 * Only the Data API gives the channels of many videos at once, with their handles.<br/>
 * With a key, one Data API request covers 50 videos. Without one, or when it fails, it's one WEB player request per video:
 * only the player response carries the category and the date (microformat). It's there even when the video isn't playable
 * with this client, so no po token or signature is needed.<br/>
 * The shared Data API key (constants.json) is never used here: every install shares its quota.
 */
internal object VideoCategoryService {
    private val TAG = VideoCategoryService::class.java.simpleName
    private val CLIENT = AppClient.WEB
    private const val MAX_PARALLEL_REQUESTS = 8
    private const val TIMEOUT_MS = 10_000L // the caller waits for the whole batch
    private const val DATA_API_TIMEOUT_MS = 5_000L // the player lookup still has its own time after it
    private const val MAX_RETRIES = 2
    private const val MAX_DATA_API_IDS = 50
    private const val KEY_ERROR_PAUSE_MS = 60 * 60 * 1_000L
    private const val QUOTA_TIME_ZONE = "America/Los_Angeles" // the daily quota resets at midnight Pacific Time
    private const val CHECK_VIDEO_ID = "jNQXAC9IVRw"
    private val QUOTA_REASONS = listOf("quotaExceeded", "dailyLimitExceeded")
    private const val NO_DATE = 0L // the video has no date (e.g. private)
    private val EMPTY_MICROFORMAT = PlayerMicroformatRenderer(null, null, null)

    // The fallback formats the offset without a colon, e.g. "+0530"
    private val NO_COLON_OFFSET_DATE_TIME: DateTimeFormatter = DateTimeFormatterBuilder()
        .append(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        .appendOffset("+HHmm", "Z")
        .toFormatter()

    // The Data API gives the category id, the player its name (in English)
    private val CATEGORY_NAMES = mapOf(
        "1" to "Film & Animation", "2" to "Autos & Vehicles", "10" to "Music", "15" to "Pets & Animals", "17" to "Sports",
        "18" to "Short Movies", "19" to "Travel & Events", "20" to "Gaming", "21" to "Videoblogging", "22" to "People & Blogs",
        "23" to "Comedy", "24" to "Entertainment", "25" to "News & Politics", "26" to "Howto & Style", "27" to "Education",
        "28" to "Science & Technology", "29" to "Nonprofits & Activism", "30" to "Movies", "31" to "Anime/Animation",
        "32" to "Action/Adventure", "33" to "Classics", "34" to "Comedy", "35" to "Documentary", "36" to "Drama", "37" to "Family",
        "38" to "Foreign", "39" to "Horror", "40" to "Sci-Fi/Fantasy", "41" to "Thriller", "42" to "Shorts", "43" to "Shows",
        "44" to "Trailers"
    )
    private val mVideoCategoryApi = RetrofitHelper.create(VideoCategoryApi::class.java)
    private val mYouTubeDataApi = RetrofitHelper.create(YouTubeDataApi::class.java)
    private val mExecutor = Executors.newFixedThreadPool(MAX_PARALLEL_REQUESTS)

    // The key that failed (e.g. out of quota) isn't tried again until then
    @Volatile
    private var mFailedKey: String? = null

    @Volatile
    private var mRetryKeyAfterMs = 0L

    /**
     * @return video id -> category. Failed videos are left out.
     */
    fun getCategories(videoIds: List<String>): Map<String, VideoCategory> {
        val ids = videoIds.distinct()

        if (ids.isEmpty()) {
            return emptyMap()
        }

        val result = mutableMapOf<String, VideoCategory>()

        getDataApiKey()?.let { result.putAll(getDataApiCategories(ids, it)) }

        val dataApiCount = result.size

        result.putAll(getPlayerCategories(ids.filterNot { result.containsKey(it) }))

        Log.d(TAG, String.format("Categories of %s videos: %s from the Data API, %s from the player", ids.size, dataApiCount, result.size - dataApiCount))

        return result
    }

    /**
     * The Data API only, no player fallback (e.g. for videos whose category is known already)
     * @return video id -> category with topics, empty without a usable key. Failed videos are left out.
     */
    fun getTopics(videoIds: List<String>): Map<String, VideoCategory> {
        val ids = videoIds.distinct()
        val key = getDataApiKey()

        if (ids.isEmpty() || key == null) {
            return emptyMap()
        }

        val result = getDataApiCategories(ids, key)

        Log.d(TAG, String.format("Topics of %s videos: %s from the Data API", ids.size, result.size))

        return result
    }

    /**
     * The Data API with the user's own key, the player for the videos it didn't give
     * @return video id -> publish time (ms), [NO_DATE] when the video has none. Failed videos are left out.
     */
    fun getPublishedDates(videoIds: List<String>): Map<String, Long> {
        val ids = videoIds.distinct()

        if (ids.isEmpty()) {
            return emptyMap()
        }

        val result = mutableMapOf<String, Long>()

        getDataApiKey()?.let { result.putAll(getDataApiDates(ids, it)) }

        val dataApiCount = result.size

        result.putAll(getPlayerValues(ids.filterNot { result.containsKey(it) }, ::getPublishedDate))

        Log.d(TAG, String.format("Publish dates of %s videos: %s from the Data API, %s from the player", ids.size, dataApiCount, result.size - dataApiCount))

        return result
    }

    /**
     * The channel's name, the view count and the publish date of the videos, as they are now (e.g. for a playlist kept on this
     * device, whose cards were saved with the texts of then). The Data API with the user's own key, then the player for the ones of
     * [playerVideoIds] it didn't give: one request per video.
     * @return video id -> details. Failed videos are left out. One the player told nothing of (e.g. deleted) has its details null.
     */
    fun getVideoCardDetails(videoIds: List<String>, playerVideoIds: Collection<String>): Map<String, VideoCardDetails> {
        val ids = videoIds.distinct()

        if (ids.isEmpty()) {
            return emptyMap()
        }

        val result = mutableMapOf<String, VideoCardDetails>()

        getDataApiKey()?.let { result.putAll(getDataApiCardDetails(ids, it)) }

        val dataApiCount = result.size

        result.putAll(getPlayerValues(ids.filter { it in playerVideoIds && !result.containsKey(it) }, ::getCardDetails))

        Log.d(TAG, String.format("Card details of %s videos: %s from the Data API, %s from the player", ids.size, dataApiCount, result.size - dataApiCount))

        return result
    }

    /**
     * The Data API only, two requests per 50 videos (the channels, then their handles and names): the player has no handle,
     * the caller looks up the rest its own way
     * @return video id -> the channel that uploaded it, empty without a usable key.
     * The videos whose channel has no handle, or whose lookup failed, are left out.
     */
    fun getVideoChannels(videoIds: List<String>): Map<String, VideoChannel> {
        val ids = videoIds.distinct()
        val key = getDataApiKey()

        if (ids.isEmpty() || key == null) {
            return emptyMap()
        }

        val channelIds = mutableMapOf<String, String>()

        getDataApiItems(ids, key) {
            requestDataApi(DataApiCalls.PURPOSE_VIDEO_CHANNELS, mYouTubeDataApi.getVideoChannelIds(it.joinToString(","), key))
        }.forEach { item ->
            val videoId = item.id ?: return@forEach
            item.snippet?.channelId?.let { channelIds[videoId] = it }
        }

        val channels = mutableMapOf<String, SnippetWrapper>()

        getDataApiItems(channelIds.values.distinct(), key) {
            requestDataApi(DataApiCalls.PURPOSE_CHANNEL_HANDLES, mYouTubeDataApi.getChannelUrls(it.joinToString(","), key))
        }.forEach { item ->
            item.id?.let { channels[it] = item }
        }

        val result = combineChannels(channelIds, channels.mapValues { it.value.getChannelUrl() }, channels.mapValues { it.value.getTitle() })

        Log.d(TAG, String.format("Channels of %s videos: %s from the Data API", ids.size, result.size))

        return result
    }

    /**
     * @param channelIds video id -> its channel id
     * @param channelUrls channel id -> its custom url: the handle, or an older custom url without the "@" that isn't one
     * @param channelTitles channel id -> its name
     * @return video id -> its channel, the ones with a handle
     */
    internal fun combineChannels(
        channelIds: Map<String, String>,
        channelUrls: Map<String, String?>,
        channelTitles: Map<String, String?>
    ): Map<String, VideoChannel> {
        val result = mutableMapOf<String, VideoChannel>()

        for ((videoId, channelId) in channelIds) {
            val handle = channelUrls[channelId]?.takeIf { it.length > 1 && it.startsWith("@") } ?: continue
            result[videoId] = VideoChannelItem(channelId, handle, channelTitles[channelId])
        }

        return result
    }

    /**
     * The player only: the Data API gives a premiere the same live details as a stream
     * @return video id -> the video is a live stream that ended. The live and upcoming ones are left out, like the failed ones.
     */
    fun getStreamed(videoIds: List<String>): Map<String, Boolean> {
        val ids = videoIds.distinct()

        if (ids.isEmpty()) {
            return emptyMap()
        }

        val result = getPlayerValues(ids, ::getStreamed)

        Log.d(TAG, String.format("Live streams of %s videos: %s known, %s streamed", ids.size, result.size, result.count { it.value }))

        return result
    }

    /**
     * One Data API request (1 quota unit)
     * @return why the key doesn't work, empty when it works
     */
    fun checkKey(key: String): String {
        val result = requestTopics(listOf(CHECK_VIDEO_ID), key, DataApiCalls.PURPOSE_KEY_CHECK)

        val error = result.error ?: run {
            if (key == mFailedKey) {
                mFailedKey = null
            }

            return ""
        }

        return error.message
    }

    private fun getDataApiKey(): String? {
        val key = MediaServiceData.instance().dataApiKey ?: return null

        return if (key == mFailedKey && System.currentTimeMillis() < mRetryKeyAfterMs) null else key
    }

    /**
     * @return the videos found. The ones missing are left to the player lookup.
     */
    private fun getDataApiCategories(videoIds: List<String>, key: String): Map<String, VideoCategory> {
        val result = mutableMapOf<String, VideoCategory>()

        getDataApiItems(videoIds, key) { requestTopics(it, key) }.forEach { item ->
            val videoId = item.id ?: return@forEach
            val categoryId = item.getCategoryId()
            result[videoId] = VideoCategoryItem(CATEGORY_NAMES[categoryId] ?: categoryId ?: "", item.getTopics())
        }

        return result
    }

    /**
     * @return the videos found. The ones missing are left to the player lookup (e.g. private).
     */
    private fun getDataApiDates(videoIds: List<String>, key: String): Map<String, Long> {
        val result = mutableMapOf<String, Long>()

        getDataApiItems(videoIds, key) {
            requestDataApi(DataApiCalls.PURPOSE_DATES, mYouTubeDataApi.getVideoPublishedDates(it.joinToString(","), key))
        }.forEach { item ->
            val videoId = item.id ?: return@forEach
            parseDateMs(item.getPublishedAt())?.let { result[videoId] = it }
        }

        return result
    }

    /**
     * @return the videos found. The ones missing are left to the player lookup (e.g. private).
     */
    private fun getDataApiCardDetails(videoIds: List<String>, key: String): Map<String, VideoCardDetails> {
        val result = mutableMapOf<String, VideoCardDetails>()

        getDataApiItems(videoIds, key) {
            requestDataApi(DataApiCalls.PURPOSE_CARD_DETAILS, mYouTubeDataApi.getVideoCardDetails(it.joinToString(","), key))
        }.forEach { item ->
            val videoId = item.id ?: return@forEach
            result[videoId] = VideoCardDetails(item.getChannelTitle(), item.getViewCount(), parseDateMs(item.getPublishedAt()))
        }

        return result
    }

    /**
     * Up to 50 videos per request, the requests run in parallel. A key error pauses the key (see [onKeyError]).
     * @return the items of the requests that worked
     */
    private fun getDataApiItems(videoIds: List<String>, key: String, request: (List<String>) -> DataApiResult): List<SnippetWrapper> {
        val tasks = videoIds.chunked(MAX_DATA_API_IDS).map { ids -> Callable { request(ids) } }

        // The unfinished ones are cancelled on timeout
        val futures = mExecutor.invokeAll(tasks, DATA_API_TIMEOUT_MS, TimeUnit.MILLISECONDS)

        val result = mutableListOf<SnippetWrapper>()

        for (future in futures) {
            if (future.isCancelled) {
                continue
            }

            val dataApiResult = runCatching { future.get() }.getOrNull() ?: continue
            val error = dataApiResult.error

            if (error != null) {
                onKeyError(key, error)
                continue
            }

            dataApiResult.response?.items?.forEach { item -> item?.let { result.add(it) } }
        }

        return result
    }

    private fun onKeyError(key: String, error: DataApiError) {
        Log.e(TAG, String.format("Data API error %s: %s", error.code, error.message))

        val pauseUntilMs = when {
            error.reason in QUOTA_REASONS -> getQuotaResetMs()

            error.code == 400 || error.code == 401 || error.code == 403 -> System.currentTimeMillis() + KEY_ERROR_PAUSE_MS

            // e.g. a wrong key
            else -> return // e.g. a network error, try again with the next batch
        }

        mRetryKeyAfterMs = pauseUntilMs
        mFailedKey = key
    }

    private fun getQuotaResetMs(): Long {
        val zone = ZoneId.of(QUOTA_TIME_ZONE)
        return LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    }

    private fun requestTopics(videoIds: List<String>, key: String, purpose: String = DataApiCalls.PURPOSE_TOPICS): DataApiResult = requestDataApi(purpose, mYouTubeDataApi.getVideoTopics(videoIds.joinToString(","), key))

    /**
     * Told to the app's diagnostics as it ends (see DataApiCalls)
     *
     * @param purpose one of DataApiCalls' PURPOSE_ constants
     */
    private fun requestDataApi(purpose: String, wrapper: Call<SnippetResponse?>): DataApiResult {
        val ts = System.currentTimeMillis()
        val startNs = System.nanoTime()
        val url = runCatching { wrapper.request().url }.getOrNull()

        val result = try {
            requestDataApi(wrapper, url?.host)
        } catch (e: RuntimeException) {
            tellCall(purpose, url, ts, startNs, null, e)
            throw e
        }

        tellCall(purpose, url, ts, startNs, result, null)

        return result
    }

    /**
     * Each error names the server's host after it, e.g. "timed out (www.googleapis.com)": the key's check tells it to the user
     *
     * @param host of the request
     */
    private fun requestDataApi(wrapper: Call<SnippetResponse?>, host: String?): DataApiResult {
        val response = try {
            RetrofitHelper.getResponse(wrapper)
        } catch (e: IllegalStateException) { // network error
            // Its message has the request's URL (see RetrofitHelper#getResponse)
            val connectionError = ConnectionErrors.describe(e)
            val message = ConnectionErrors.describeWithHost(e) ?: RetrofitHelper.withHost((e.cause ?: e).toString(), host)

            return DataApiResult(null, DataApiError(0, null, message, connectionError, connectionError == null && isInterrupted(e)))
        }

        if (response == null) { // it couldn't connect (see RetrofitHelper#takeConnectException)
            val connectException = RetrofitHelper.takeConnectException()
            val connectionError = connectException?.let { ConnectionErrors.describe(it) ?: ConnectionErrors.REFUSED }

            return DataApiResult(
                null,
                DataApiError(
                    0,
                    null,
                    RetrofitHelper.withHost(connectionError ?: "empty answer", host),
                    connectionError
                )
            )
        }

        val code = response.code()

        if (!response.isSuccessful) {
            val body = runCatching { response.errorBody()?.string() }.getOrNull()
            // A malformed body is a SerializationException: the error stays null
            val error = runCatching { body?.let { ERROR_JSON.decodeFromString<ErrorResponse>(it) }?.error }.getOrNull()

            // The one that answered, after any redirect
            return DataApiResult(
                null,
                DataApiError(
                    code,
                    error?.errors?.firstOrNull()?.reason,
                    RetrofitHelper.withHost(error?.message ?: "HTTP $code", response.raw().request.url.host)
                ),
                code
            )
        }

        return DataApiResult(response.body(), null, code)
    }

    /**
     * Without its query: the key and the video ids are never told
     *
     * @param thrown why it failed, when it was thrown rather than returned
     */
    private fun tellCall(purpose: String, url: HttpUrl?, ts: Long, startNs: Long, result: DataApiResult?, thrown: RuntimeException?) {
        val error = result?.error
        val outcome = when {
            thrown != null -> DataApiCalls.RESULT_FAILED
            error == null -> DataApiCalls.RESULT_OK
            error.code > 0 -> DataApiCalls.RESULT_HTTP_ERROR
            error.isCancelled -> DataApiCalls.RESULT_CANCELLED
            else -> DataApiCalls.RESULT_FAILED
        }
        val message = error?.message ?: thrown?.let { RetrofitHelper.withHost(it.toString(), url?.host) }
        val items = if (outcome == DataApiCalls.RESULT_OK) result?.response?.items?.size ?: 0 else -1

        // The lookup stopped waiting for it: it cancelled its future, which interrupts the thread (see getDataApiItems)
        DataApiCalls.tell(
            DataApiCalls.Call(
                purpose, url?.newBuilder()?.query(null)?.fragment(null)?.build()?.toString() ?: "", ts,
                url?.queryParameter("id")?.split(',')?.size ?: 0, (System.nanoTime() - startNs) / 1_000_000, outcome,
                result?.code ?: -1, items, error?.reason, message, error?.connectionError, Thread.currentThread().isInterrupted
            )
        )
    }

    /**
     * The request was interrupted, not timed out: its thread was (the lookup stopped waiting for it, see getDataApiItems)
     */
    private fun isInterrupted(error: Throwable): Boolean {
        if (Thread.currentThread().isInterrupted) {
            return true
        }

        var cause: Throwable? = error

        while (cause != null) {
            if (cause is InterruptedIOException && cause !is SocketTimeoutException) {
                return true
            }

            val next = cause.cause
            cause = if (next === cause) null else next
        }

        return false
    }

    /**
     * @return video id -> category (empty when the video has none). Failed videos are left out.
     */
    private fun getPlayerCategories(videoIds: List<String>): Map<String, VideoCategory> = getPlayerValues(videoIds, ::getCategory).mapValues { VideoCategoryItem(it.value, null) }

    /**
     * One request per video, a few at a time.
     * @return video id -> what the lookup found. Failed videos are left out.
     */
    private fun <T> getPlayerValues(videoIds: List<String>, lookup: (String) -> T?): Map<String, T> {
        if (videoIds.isEmpty()) {
            return emptyMap()
        }

        val tasks = videoIds.map { videoId -> Callable { videoId to lookup(videoId) } }

        // The unfinished ones are cancelled on timeout
        val futures = mExecutor.invokeAll(tasks, TIMEOUT_MS, TimeUnit.MILLISECONDS)

        val result = mutableMapOf<String, T>()

        for (future in futures) {
            if (future.isCancelled) {
                continue
            }

            val (videoId, value) = runCatching { future.get() }.getOrNull() ?: continue
            value?.let { result[videoId] = it }
        }

        return result
    }

    /**
     * @return the category, empty when the video has none or null when every request failed
     */
    private fun getCategory(videoId: String): String? = getMicroformat(videoId)?.let { it.category ?: "" }

    /**
     * @return the publish time (ms), [NO_DATE] when the video has none (e.g. private) or null when every request failed
     */
    private fun getPublishedDate(videoId: String): Long? = getMicroformat(videoId)?.let { parseDateMs(it.publishDate ?: it.uploadDate) ?: NO_DATE }

    /**
     * @return null when every request failed. What the response doesn't tell is null, all of it when it tells nothing (e.g. a
     * deleted video, or a bot check).
     */
    private fun getCardDetails(videoId: String): VideoCardDetails? {
        val result = getPlayerResult(videoId) ?: return null
        val microformat = result.microformat?.playerMicroformatRenderer

        return VideoCardDetails(
            result.videoDetails?.author,
            result.videoDetails?.viewCount?.toLongOrNull(),
            parseDateMs(microformat?.publishDate ?: microformat?.uploadDate)
        )
    }

    /**
     * @return whether the video is a live stream that ended, null when it's live or upcoming or every request failed
     */
    private fun getStreamed(videoId: String): Boolean? = getPlayerResult(videoId)?.let { isStreamed(it) }

    /**
     * A live stream that ended. A premiere isn't one, it has the live details too.
     * @return null while it's live or upcoming, or when the response doesn't tell (e.g. a bot check, a removed video): it isn't known yet
     */
    internal fun isStreamed(result: VideoCategoryResult): Boolean? {
        val details = result.videoDetails ?: return null
        val isLiveContent = details.isLiveContent ?: return null
        val isLiveNow = result.microformat?.playerMicroformatRenderer?.liveBroadcastDetails?.isLiveNow

        if (details.isUpcoming == true || isLiveNow == true) {
            return null
        }

        return isLiveContent
    }

    /**
     * @return the microformat, empty when the response has none or null when every request failed
     */
    private fun getMicroformat(videoId: String): PlayerMicroformatRenderer? = getPlayerResult(videoId)?.let { it.microformat?.playerMicroformatRenderer ?: EMPTY_MICROFORMAT }

    /**
     * Retries a failed request [MAX_RETRIES] times.
     * @return null when every request failed
     */
    private fun getPlayerResult(videoId: String): VideoCategoryResult? {
        for (attempt in 0..MAX_RETRIES) {
            if (Thread.currentThread().isInterrupted) {
                return null // the batch timed out or was dropped
            }

            val result = requestCategory(videoId)

            if (result != null) {
                return result
            }
        }

        return null
    }

    /**
     * @param date e.g. "2026-09-27T09:00:14-07:00" (the player), "2026-09-27T16:00:14Z" (the Data API) or "2026-09-27"
     * @return the time (ms) or null when it can't be read
     */
    internal fun parseDateMs(date: String?): Long? {
        if (date.isNullOrEmpty()) {
            return null
        }

        return runCatching {
            if (date.contains('T')) {
                val parsed = try {
                    OffsetDateTime.parse(date, DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                } catch (e: DateTimeParseException) {
                    OffsetDateTime.parse(date, NO_COLON_OFFSET_DATE_TIME)
                }
                parsed.toInstant().truncatedTo(ChronoUnit.SECONDS).toEpochMilli()
            } else {
                LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }
        }.getOrNull()
    }

    private fun requestCategory(videoId: String): VideoCategoryResult? {
        val query = QueryBuilder(CLIENT)
            .setVideoId(videoId)
            .build()

        // A call runs once: a retry needs a new one
        val wrapper = mVideoCategoryApi.getVideoCategory(
            query,
            AppService.instance().getVisitorData(),
            CLIENT.userAgent,
            CLIENT.innerTubeName,
            CLIENT.clientVersion
        )

        // No auth: the lookup shouldn't touch the account
        RetrofitOkHttpHelper.addAuthSkip(wrapper.request())

        val response = try {
            RetrofitHelper.getResponse(wrapper)
        } catch (e: IllegalStateException) { // network error
            return null
        }

        return if (response?.isSuccessful == true) response.body() else null
    }

    /**
     * @property code the server's answer, -1 for none
     */
    private class DataApiResult(val response: SnippetResponse?, val error: DataApiError?, val code: Int = -1)

    /**
     * @property code the server's answer, 0 for none
     * @property message with the server's host after it (see RetrofitHelper#withHost)
     * @property connectionError it couldn't connect, e.g. "timed out" (see ConnectionErrors)
     * @property isCancelled interrupted before its answer, not timed out
     */
    private class DataApiError(
        val code: Int,
        val reason: String?,
        val message: String,
        val connectionError: String? = null,
        val isCancelled: Boolean = false
    )

    // The error bodies have more fields than the ones read here (e.g. status, details), and any of these can be missing
    private val ERROR_JSON = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class ErrorResponse(val error: ErrorBody? = null)

    @Serializable
    private data class ErrorBody(val code: Int? = null, val message: String? = null, val errors: List<ErrorItem?>? = null)

    @Serializable
    private data class ErrorItem(val reason: String? = null)
}
