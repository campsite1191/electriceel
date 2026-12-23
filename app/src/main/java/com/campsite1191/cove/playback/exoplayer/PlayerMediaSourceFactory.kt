package com.campsite1191.cove.playback.exoplayer

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.text.TextUtils
import android.util.Log
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.Util
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cronet.CronetDataSource
import androidx.media3.datasource.cronet.CronetEngineWrapper
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.dash.DashChunkSource
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.dash.DefaultDashChunkSource
import androidx.media3.exoplayer.dash.manifest.DashManifest
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.dash.manifest.Period
import androidx.media3.exoplayer.dash.manifest.ProgramInformation
import androidx.media3.exoplayer.dash.manifest.ServiceDescriptionElement
import androidx.media3.exoplayer.dash.manifest.UtcTimingElement
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.smoothstreaming.DefaultSsChunkSource
import androidx.media3.exoplayer.smoothstreaming.SsMediaSource
import androidx.media3.exoplayer.source.MediaParserExtractorAdapter
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint
import com.campsite1191.cove.media.googlecommon.common.helpers.DefaultHeaders
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.sabr.DefaultSabrChunkSource
import com.campsite1191.cove.media.sabr.SabrChunkSource
import com.campsite1191.cove.media.sabr.SabrMediaSource
import com.campsite1191.cove.media.sabr.manifest.SabrManifest
import com.campsite1191.cove.media.sabr.manifest.SabrManifestBuilder
import com.campsite1191.cove.media.sabr.parser.misc.SabrExtractorInput
import com.campsite1191.cove.playback.exoplayer.dash.YouTubeDashManifestFactory
import com.campsite1191.cove.playback.exoplayer.errors.DashDefaultLoadErrorHandlingPolicy
import com.campsite1191.cove.playback.exoplayer.errors.SabrDefaultLoadErrorHandlingPolicy
import com.campsite1191.cove.playback.exoplayer.errors.TrackErrorFixer
import com.campsite1191.cove.playback.exoplayer.other.CancelableCalls
import com.campsite1191.cove.playback.exoplayer.other.SabrLiveHeadFetcher
import com.campsite1191.cove.playback.exoplayer.other.SabrSessionRefresher
import com.campsite1191.cove.util.NetworkEngineFallback
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.cronet.CronetManager
import com.campsite1191.cove.util.helpers.FileHelpers
import com.campsite1191.cove.util.okhttp.OkHttpManager
import com.campsite1191.cove.util.proxy.ProxySettings
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Builds the Media3 sources of the video formats YouTube's media service fetched: SABR, DASH, HLS,
 * SmoothStreaming and progressive URLs, with the app's data sources, timeouts and engine fallback.
 */
class PlayerMediaSourceFactory(appContext: Context) {
    private val context: Context = appContext
    private var trackErrorFixer: TrackErrorFixer? = null
    private var streamsRefreshListener: SabrSessionRefresher.Listener? = null
    private var mediaDataSourceFactory: DataSource.Factory? = null
    private var sabrMediaDataSourceFactory: DataSource.Factory? = null
    private var dashMediaDataSourceFactory: DataSource.Factory? = null

    /**
     * The engine the factories above were built for (see #getDataSource), -1 before the first: they're built again for another (e.g. the
     * one OkHttp a video's SABR response asked for, see NetworkEngineFallback, and the chosen one for the next video)
     */
    private var builtDataSource = -1

    /**
     * The engine the factories above were built with (see Utils#NETWORK_ENGINE_OKHTTP), null before the first: not always the one
     * chosen, nor the one that would be built now (see #getBuiltEngine)
     */
    private var builtEngine: String? = null

    /**
     * The video's metadata, on the MediaItem of each source made after it's set (see #createMediaItem): the media session reads it
     */
    private var mediaMetadata: MediaMetadata? = null

    init {
        ValidatedNetworkState.install(context)
        // A canceled load's OkHttp call is aborted, e.g. on a seek (see CancelableCalls)
        CancelableCalls.install()
    }

    fun fromSabrFormatInfo(formatInfo: MediaItemFormatInfo): MediaSource = buildSabrMediaSource(formatInfo)

    fun fromDashFormatInfo(formatInfo: MediaItemFormatInfo): MediaSource = buildDashMediaSource(formatInfo)

    fun fromDashManifest(dashManifest: InputStream): MediaSource = buildMPDMediaSource(DASH_MANIFEST_URI, dashManifest)

    fun fromDashManifestUrl(dashManifestUrl: String): MediaSource =
        buildMediaSource(Uri.parse(dashManifestUrl), DASH_MANIFEST_EXTENSION)

    fun fromHlsPlaylist(hlsPlaylist: String): MediaSource =
        buildMediaSource(Uri.parse(hlsPlaylist), HLS_PLAYLIST_EXTENSION)

    fun fromUrlList(urlList: List<String>): MediaSource {
        val mediaSources = Array(urlList.size) { i -> buildMediaSource(Uri.parse(urlList[i]), null) }

        // return mediaSources.length == 1 ? mediaSources[0] : new ConcatenatingMediaSource(mediaSources); // or playlist
        return mediaSources[0] // item with max resolution
    }

    private fun buildDataSourceFactory(useBandwidthMeter: Boolean, readTimeoutMs: Int): DataSource.Factory {
        val meter = if (useBandwidthMeter) getBandwidthMeter() else null
        val httpFactory = buildHttpDataSourceFactory(useBandwidthMeter, readTimeoutMs)
        val factory = DefaultDataSource.Factory(context, httpFactory)

        if (meter != null) {
            factory.setTransferListener(meter)
        }

        return factory
    }

    /**
     * The media's requests with the short read timeout, or the long one on a slow path (see AdaptiveReadTimeout)
     */
    private fun buildAdaptiveDataSourceFactory(readTimeoutMs: Int): DataSource.Factory =
        AdaptiveReadTimeout.wrap(
            buildDataSourceFactory(USE_BANDWIDTH_METER, readTimeoutMs),
            buildDataSourceFactory(USE_BANDWIDTH_METER, AdaptiveReadTimeout.STRETCHED_MS),
            readTimeoutMs
        )

    /**
     * The engine of the player's connections: the one chosen in the settings, unless a video's SABR response asked for OkHttp (see
     * NetworkEngineFallback).
     */
    private fun getDataSource(): Int =
        if (NetworkEngineFallback.isOkHttp()) {
            PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP
        } else {
            PlayerTweaksDataEntryPoint.from(context).playerDataSource
        }

    /**
     * The engine the sources are made with: the chosen one, but OkHttp when the app's proxy is on. Cronet has no in-app proxy
     * support and only follows the Android system proxy (see CronetManager), while the OkHttp stack uses the app's.
     */
    private fun getEffectiveDataSource(): Int {
        val source = getDataSource()

        return if (source == PlayerTweaksData.PLAYER_DATA_SOURCE_CRONET && ProxySettings.config.isUsable) {
            PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP
        } else {
            source
        }
    }

    /**
     * The factories are kept for the sources made, they're built for the engine of the time: another one is asked for (e.g. OkHttp for
     * a video, then the chosen one for the next) makes them anew
     */
    private fun releaseIfEngineChanged() {
        if (builtDataSource != -1 && builtDataSource != getEffectiveDataSource()) {
            release()
        }
    }

    /**
     * Returns a new HttpDataSource factory.
     *
     * @param useBandwidthMeter Whether to set the bandwidth meter as a listener to the new
     *                          DataSource factory.
     * @return A new HttpDataSource factory.
     */
    private fun buildHttpDataSourceFactory(useBandwidthMeter: Boolean, readTimeoutMs: Int): HttpDataSource.Factory {
        val source = getEffectiveDataSource()
        builtDataSource = source
        val meter = if (useBandwidthMeter) getBandwidthMeter() else null

        if (source == PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP) {
            builtEngine = Utils.NETWORK_ENGINE_OKHTTP
            return buildOkHttpDataSourceFactory(meter, readTimeoutMs)
        }

        if (source == PlayerTweaksData.PLAYER_DATA_SOURCE_CRONET && CronetManager.getEngine(context) != null) {
            builtEngine = Utils.NETWORK_ENGINE_CRONET
            return buildCronetDataSourceFactory(meter, readTimeoutMs)
        }

        builtEngine = Utils.NETWORK_ENGINE_DEFAULT
        return buildDefaultHttpDataSourceFactory(meter, readTimeoutMs)
    }

    /**
     * The engine the sources made go over, for a start's record (see VideoStarts#onPrepare): the one their factories were built with,
     * null when none is built.
     */
    fun getBuiltEngine(): String? = builtEngine

    /**
     * The video's metadata for the sources made from now on, null to clear it
     */
    fun setMediaMetadata(mediaMetadata: MediaMetadata?) {
        this.mediaMetadata = mediaMetadata
    }

    /**
     * The item of a source: its URI's, with the video's metadata when known (see #setMediaMetadata). Null for a source with no URI of its
     * own (a SABR manifest's, a DASH manifest built in code).
     */
    private fun createMediaItem(uri: Uri?): MediaItem {
        val mediaItem = if (uri != null) MediaItem.fromUri(uri) else MediaItem.EMPTY
        val mediaMetadata = mediaMetadata

        return if (mediaMetadata != null) mediaItem.buildUpon().setMediaMetadata(mediaMetadata).build() else mediaItem
    }

    @Suppress("DEPRECATION")
    private fun buildMediaSource(uri: Uri, overrideExtension: String?): MediaSource {
        val type = if (TextUtils.isEmpty(overrideExtension)) {
            Util.inferContentType(uri)
        } else {
            Util.inferContentType(".$overrideExtension")
        }

        return when (type) {
            C.TYPE_SS -> {
                val ssSource = SsMediaSource.Factory(
                    getSsChunkSourceFactory(),
                    getMediaDataSourceFactory()
                ).createMediaSource(createMediaItem(uri))
                trackErrorFixer?.let { ssSource.addEventListener(Utils.sHandler, it) }
                ssSource
            }
            C.TYPE_DASH -> {
                val dashSource = DashMediaSource.Factory(
                    getDashChunkSourceFactory(),
                    getMediaDataSourceFactory()
                )
                    // Don't make static! Need state reset for each live source.
                    .setManifestParser(LiveDashManifestParser())
                    .setLoadErrorHandlingPolicy(DashDefaultLoadErrorHandlingPolicy())
                    .createMediaSource(createMediaItem(uri))
                trackErrorFixer?.let { dashSource.addEventListener(Utils.sHandler, it) }
                dashSource
            }
            C.TYPE_HLS -> {
                val hlsSource = HlsMediaSource.Factory(getMediaDataSourceFactory()).createMediaSource(createMediaItem(uri))
                trackErrorFixer?.let { hlsSource.addEventListener(Utils.sHandler, it) }
                hlsSource
            }
            C.TYPE_OTHER -> {
                // MediaParser, the platform's extractor (API 30+) in place of Media3's default ones
                val extractorSource = ProgressiveMediaSource.Factory(
                    getMediaDataSourceFactory(), MediaParserExtractorAdapter.FACTORY
                ).createMediaSource(createMediaItem(uri))
                trackErrorFixer?.let { extractorSource.addEventListener(Utils.sHandler, it) }
                extractorSource
            }
            else -> throw IllegalStateException("Unsupported type: $type")
        }
    }

    private fun buildSabrMediaSource(formatInfo: MediaItemFormatInfo): MediaSource {
        val manifest = getSabrManifest(formatInfo)

        // The server asks for the player response again, e.g. as the session expires about 6 h into a video: a new one is swapped in
        // while the video plays
        val videoId = formatInfo.videoId
        if (videoId != null) {
            manifest.setSessionRefresher(SabrSessionRefresher(videoId, streamsRefreshListener))
        }

        // Are you using FrameworkSampleSource or ExtractorSampleSource when you build your player?
        val sabrSource = SabrMediaSource.Factory(getSabrChunkSourceFactory())
            .setMediaItem(createMediaItem(null))
            .setLoadErrorHandlingPolicy(SabrDefaultLoadErrorHandlingPolicy())
            .createMediaSource(manifest)
        trackErrorFixer?.let { sabrSource.addEventListener(Utils.sHandler, it) }
        return sabrSource
    }

    private fun buildDashMediaSource(formatInfo: MediaItemFormatInfo): MediaSource {
        // Are you using FrameworkSampleSource or ExtractorSampleSource when you build your player?
        // A stream that ended and isn't processed yet: asked for by segment number as it was live, 1 s segments too
        val endedStreamPrefetcher = LiveSegmentPrefetcher.ofEndedStream(formatInfo, getDashMediaDataSourceFactory())
        val chunkSourceFactory = when {
            endedStreamPrefetcher != null -> getEndedStreamPrefetchChunkSourceFactory(endedStreamPrefetcher)
            !formatInfo.isLive -> getDashFormatsChunkSourceFactory()
            LiveSegmentPrefetcher.isNeeded(formatInfo.segmentDurationUs) -> getLivePrefetchChunkSourceFactory()
            else -> getDashChunkSourceFactory() // see getDashFormatsChunkSourceFactory
        }
        val dashSource = DashMediaSource.Factory(chunkSourceFactory, null)
            .setLoadErrorHandlingPolicy(DashDefaultLoadErrorHandlingPolicy())
            .createMediaSource(getManifest(formatInfo), createMediaItem(Uri.EMPTY))
        trackErrorFixer?.let { dashSource.addEventListener(Utils.sHandler, it) }
        return dashSource
    }

    private fun buildMPDMediaSource(uri: Uri, mpdContent: InputStream): MediaSource {
        // Are you using FrameworkSampleSource or ExtractorSampleSource when you build your player?
        val dashSource = DashMediaSource.Factory(getDashChunkSourceFactory(), null)
            .setLoadErrorHandlingPolicy(DashDefaultLoadErrorHandlingPolicy())
            .createMediaSource(getManifest(uri, mpdContent), createMediaItem(uri))
        trackErrorFixer?.let { dashSource.addEventListener(Utils.sHandler, it) }
        return dashSource
    }

    private fun buildMPDMediaSource(uri: Uri, mpdContent: String?): MediaSource? {
        if (mpdContent.isNullOrEmpty()) {
            Log.e(TAG, "Can't build media source. MpdContent is null or empty. $mpdContent")
            return null
        }

        // Are you using FrameworkSampleSource or ExtractorSampleSource when you build your player?
        val dashSource = DashMediaSource.Factory(DefaultDashChunkSource.Factory(getMediaDataSourceFactory()), null)
            .createMediaSource(getManifest(uri, mpdContent), createMediaItem(uri))
        trackErrorFixer?.let { dashSource.addEventListener(Utils.sHandler, it) }
        return dashSource
    }

    private fun getSabrManifest(formatInfo: MediaItemFormatInfo): SabrManifest =
        SabrManifestBuilder().build(formatInfo)

    private fun getManifest(formatInfo: MediaItemFormatInfo): DashManifest = YouTubeDashManifestFactory().create(formatInfo)

    private fun getManifest(uri: Uri, mpdContent: InputStream): DashManifest {
        val parser = StaticDashManifestParser()

        return try {
            parser.parse(uri, mpdContent)
        } catch (e: IOException) {
            throw IllegalStateException("Malformed mpd file:\n$mpdContent", e)
        }
    }

    private fun getManifest(uri: Uri, mpdContent: String): DashManifest {
        val parser = StaticDashManifestParser()

        return try {
            parser.parse(uri, checkNotNull(FileHelpers.toStream(mpdContent)))
        } catch (e: IOException) {
            throw IllegalStateException("Malformed mpd file:\n$mpdContent", e)
        }
    }

    /**
     * Use OkHttp for networking
     */
    private fun buildOkHttpDataSourceFactory(meter: DefaultBandwidthMeter?, readTimeoutMs: Int): HttpDataSource.Factory {
        // Shares the connection pool
        val client = OkHttpManager.instance().client.newBuilder()
            .readTimeout(readTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .eventListenerFactory(AdaptiveReadTimeout.LISTENER)
            .build()
        val dataSourceFactory = OkHttpDataSource.Factory(CancelableCalls(client))
            .setUserAgent(USER_AGENT)

        if (meter != null) {
            dataSourceFactory.setTransferListener(meter)
        }

        addCommonHeaders(dataSourceFactory)
        return dataSourceFactory
    }

    /**
     * With its fallback given: the overload that takes a user agent gives the timeouts to the fallback alone, and Cronet's sources read
     * with ExoPlayer's 8 s (see CronetDataSource#DEFAULT_READ_TIMEOUT_MILLIS), not SABR's 4 s. Their open keeps its 8 s: Cronet's
     * covers the wait for the answer's headers too, which a live stream's server holds till its segment exists (hang=1, up to 5 s),
     * where OkHttp's connect timeout ends at the connection (4ZGGSAYY: Cronet openings that answered in 5.4-7.5 s).
     */
    private fun buildCronetDataSourceFactory(meter: DefaultBandwidthMeter?, readTimeoutMs: Int): HttpDataSource.Factory {
        val connectTimeoutMs = OkHttpManager.getConnectTimeoutMs().toInt()
        val fallbackFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(USER_AGENT)
            .setConnectTimeoutMs(connectTimeoutMs)
            .setReadTimeoutMs(readTimeoutMs)
            .setAllowCrossProtocolRedirects(true)

        if (meter != null) {
            fallbackFactory.setTransferListener(meter)
        }

        val dataSourceFactory = CronetDataSource.Factory(
            CronetEngineWrapper(checkNotNull(CronetManager.getEngine(context))),
            Executors.newSingleThreadExecutor()
        )
            .setConnectionTimeoutMs(CronetDataSource.DEFAULT_CONNECT_TIMEOUT_MILLIS)
            .setReadTimeoutMs(readTimeoutMs)
            .setUserAgent(USER_AGENT)
            .setFallbackFactory(fallbackFactory)

        if (meter != null) {
            dataSourceFactory.setTransferListener(meter)
        }

        addCommonHeaders(dataSourceFactory)
        return dataSourceFactory
    }

    /**
     * Use built-in component for networking
     */
    private fun buildDefaultHttpDataSourceFactory(meter: DefaultBandwidthMeter?, readTimeoutMs: Int): HttpDataSource.Factory {
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(USER_AGENT)
            .setConnectTimeoutMs(OkHttpManager.getConnectTimeoutMs().toInt())
            .setReadTimeoutMs(readTimeoutMs)
            .setAllowCrossProtocolRedirects(true) // allowCrossProtocolRedirects = true

        if (meter != null) {
            dataSourceFactory.setTransferListener(meter)
        }

        addCommonHeaders(dataSourceFactory) // cause troubles for some users
        return dataSourceFactory
    }

    fun setTrackErrorFixer(trackErrorFixer: TrackErrorFixer?) {
        this.trackErrorFixer = trackErrorFixer
    }

    /**
     * Told the formats of a SABR stream's new session, once swapped in (see SabrSessionRefresher)
     */
    fun setStreamsRefreshListener(listener: SabrSessionRefresher.Listener?) {
        streamsRefreshListener = listener
    }

    fun release() {
        mediaDataSourceFactory = null
        sabrMediaDataSourceFactory = null
        dashMediaDataSourceFactory = null
        builtDataSource = -1
        builtEngine = null
    }

    @NonNull
    private fun getSsChunkSourceFactory(): DefaultSsChunkSource.Factory =
        DefaultSsChunkSource.Factory(getMediaDataSourceFactory())

    @NonNull
    private fun getSabrChunkSourceFactory(): SabrChunkSource.Factory =
        DefaultSabrChunkSource.Factory(getSabrMediaDataSourceFactory(), MAX_SEGMENTS_PER_LOAD)

    @NonNull
    private fun getDashChunkSourceFactory(): DashChunkSource.Factory =
        DefaultDashChunkSource.Factory(getMediaDataSourceFactory(), MAX_SEGMENTS_PER_LOAD)

    /**
     * SABR answers within milliseconds when healthy. A media network that doesn't answer
     * (e.g. an ISP cache node hanging on cache misses) must fail fast, so the chunk source
     * switches to the alternate network before the buffer runs dry. An init request whose first
     * try hasn't answered in a while is sent again at once (see SabrInitRetryDataSource). A video's
     * media response that crawls is ended where it got to, for the rest to be asked for again (see
     * CrawlCutDataSource).
     */
    private fun getSabrMediaDataSourceFactory(): DataSource.Factory {
        releaseIfEngineChanged()

        var factory = sabrMediaDataSourceFactory
        if (factory == null) {
            factory = CrawlCutDataSource.wrap(
                SabrInitRetryDataSource.wrap(buildAdaptiveDataSourceFactory(SABR_READ_TIMEOUT_MS))
            )
            sabrMediaDataSourceFactory = factory
        }

        return factory
    }

    /**
     * Of a video's formats (see #fromDashFormatInfo), not a live stream's: its segments may be answered late. One the server doesn't
     * have yet is held until it exists (hang=1), up to a segment's duration (5 s), and an edge that doesn't have one cached took 9 s at
     * times (upstream SmartTube #6009). Cut at 4 s, such a segment failed every retry and the playback with them.
     */
    private fun getDashFormatsChunkSourceFactory(): DashChunkSource.Factory =
        DefaultDashChunkSource.Factory(getDashMediaDataSourceFactory(), MAX_SEGMENTS_PER_LOAD)

    /**
     * Of a live stream with short segments (see LiveSegmentPrefetcher): a new one for each stream, as it keeps the stream's segments.
     * Not the formats' read timeout (see getDashFormatsChunkSourceFactory).
     */
    private fun getLivePrefetchChunkSourceFactory(): DashChunkSource.Factory =
        DefaultDashChunkSource.Factory(LiveSegmentPrefetcher(getMediaDataSourceFactory()), MAX_SEGMENTS_PER_LOAD)

    /**
     * Of the live streams, HLS and progressive URLs. A host that doesn't answer is left as the formats' (see
     * getDashMediaDataSourceFactory). Not SABR's (see getSabrMediaDataSourceFactory). Their read timeout under the long buffering's 20 s
     * (see #LIVE_READ_TIMEOUT_MS).
     */
    private fun getMediaDataSourceFactory(): DataSource.Factory {
        releaseIfEngineChanged()

        var factory = mediaDataSourceFactory
        if (factory == null) {
            factory = GoogleVideoFallbackDataSource.wrap(
                buildDataSourceFactory(USE_BANDWIDTH_METER, LIVE_READ_TIMEOUT_MS)
            )
            mediaDataSourceFactory = factory
        }

        return factory
    }

    /**
     * A host that doesn't answer is left for the ones the YouTube app falls back to (see GoogleVideoFallback). An init chunk that hasn't
     * answered in a while is asked for again on another connection (see HedgedDataSource). A segment that crawls is ended where it got
     * to and tried again from there, under the fallback, which takes its cut for its host's failure (see CrawlCutDataSource).
     */
    private fun getDashMediaDataSourceFactory(): DataSource.Factory {
        releaseIfEngineChanged()

        var factory = dashMediaDataSourceFactory
        if (factory == null) {
            factory = HedgedDataSource.wrap(
                GoogleVideoFallbackDataSource.wrap(
                    CrawlCutDataSource.wrap(buildAdaptiveDataSourceFactory(DASH_READ_TIMEOUT_MS))
                )
            )
            dashMediaDataSourceFactory = factory
        }

        return factory
    }

    private fun getBandwidthMeter(): DefaultBandwidthMeter {
        val meter = bandwidthMeter
        return meter ?: DefaultBandwidthMeter.getSingletonInstance(context).also { bandwidthMeter = it }
    }

    private class StaticDashManifestParser : DashManifestParser() {
        override fun buildMediaPresentationDescription(
            availabilityStartTime: Long,
            durationMs: Long,
            minBufferTimeMs: Long,
            dynamic: Boolean,
            minUpdateTimeMs: Long,
            timeShiftBufferDepthMs: Long,
            suggestedPresentationDelayMs: Long,
            publishTimeMs: Long,
            programInformation: ProgramInformation?,
            utcTiming: UtcTimingElement?,
            serviceDescription: ServiceDescriptionElement?,
            location: Uri?,
            periods: List<Period>
        ): DashManifest = DashManifest(
            availabilityStartTime,
            durationMs,
            minBufferTimeMs,
            false,
            minUpdateTimeMs,
            timeShiftBufferDepthMs,
            suggestedPresentationDelayMs,
            publishTimeMs,
            programInformation,
            utcTiming,
            serviceDescription,
            location,
            periods
        )
    }

    companion object {
        private const val TAG = "PlayerMediaSourceFactory"
        private const val MAX_SEGMENTS_PER_LOAD = 1 // default - 1 (1-5)
        private const val SABR_READ_TIMEOUT_MS = 4_000

        /**
         * Of the segments of a video's formats: as SABR's. The default's 20 s is the long buffering's (see BufferingDetector), so a
         * request that hangs at the start was never retried before the error fixer changed the client or the DNS.
         */
        private const val DASH_READ_TIMEOUT_MS = SABR_READ_TIMEOUT_MS

        /**
         * Of the live streams', HLS's and progressive URLs' requests (see #getMediaDataSourceFactory): Cronet's opening limit, which they
         * already play under (a live segment's server holds its answer till the segment exists, up to 5 s). OkHttp's TLS handshake waits on
         * the read timeout: at the default 20 s, a handshake that never finished took the whole long buffering, and the player's own retry on
         * a new connection never came before it (4MCWXHZB #1, #2, #6 and D4F2MAZ4 #2, #3: TLS timed out after 20.0-20.4 s on live HLS chunks,
         * where the same network's SABR requests gave up at 4 s). Not adaptive (see AdaptiveReadTimeout): a live segment held 4-5 s is
         * its server's usual, and would give every video's requests the long limit for minutes after.
         */
        private const val LIVE_READ_TIMEOUT_MS = 8_000
        private val USER_AGENT: String = DefaultHeaders.APP_USER_AGENT

        // Media3 builds its bandwidth meter for a context (see DefaultBandwidthMeter#getSingletonInstance): made on first use
        @SuppressLint("StaticFieldLeak")
        private var bandwidthMeter: DefaultBandwidthMeter? = null
        private val DASH_MANIFEST_URI: Uri = Uri.parse("https://example.com/test.mpd")
        private const val DASH_MANIFEST_EXTENSION = "mpd"
        private const val HLS_PLAYLIST_EXTENSION = "m3u8"
        private const val USE_BANDWIDTH_METER = false

        /**
         * At the process start, before any video's formats are fetched: a live stream whose formats have no URLs is asked its head over
         * SABR (see SabrLiveHead)
         */
        @JvmStatic
        fun installSabrLiveHead() {
            SabrLiveHeadFetcher.install()
        }

        @JvmStatic
        private fun getEndedStreamPrefetchChunkSourceFactory(prefetcher: LiveSegmentPrefetcher): DashChunkSource.Factory =
            DefaultDashChunkSource.Factory(prefetcher, MAX_SEGMENTS_PER_LOAD)

        private fun addCommonHeaders(dataSourceFactory: HttpDataSource.Factory) {
            // Doesn't work
            // Trying to fix 429 error (too many requests)
            // String authorization = RetrofitOkHttpHelper.getAuthHeaders().get("Authorization");
            //
            // if (authorization != null) {
            //    dataSourceFactory.getDefaultRequestProperties().set("Authorization", authorization);
            // }

            // HeaderManager headerManager = new HeaderManager(context);
            // HashMap<String, String> headers = headerManager.getHeaders();

            // NOTE: "Accept-Encoding" should not be set manually (gzip is added by default).

            // for (String header : headers.keySet()) {
            //    if (EXO_HEADERS.contains(header)) {
            //        dataSourceFactory.getDefaultRequestProperties().set(header, headers.get(header));
            //    }
            // }

            // Emulate browser request
            // dataSourceFactory.getDefaultRequestProperties().set("accept", "*/*");
            // dataSourceFactory.getDefaultRequestProperties().set("accept-encoding", "identity"); // Next won't work: gzip, deflate, br
            // dataSourceFactory.getDefaultRequestProperties().set("accept-language", "en-US,en;q=0.9");
            // dataSourceFactory.getDefaultRequestProperties().set("dnt", "1");
            // dataSourceFactory.getDefaultRequestProperties().set("origin", "https://www.youtube.com");
            // dataSourceFactory.getDefaultRequestProperties().set("referer", "https://www.youtube.com/");
            // dataSourceFactory.getDefaultRequestProperties().set("sec-fetch-dest", "empty");
            // dataSourceFactory.getDefaultRequestProperties().set("sec-fetch-mode", "cors");
            // dataSourceFactory.getDefaultRequestProperties().set("sec-fetch-site", "cross-site");

            // WARN: Compression won't work with legacy streams.
            // "Accept-Encoding" should not be set manually (gzip is added by default).
            // Otherwise you should do decompression yourself.
            // Source: https://stackoverflow.com/questions/18898959/httpurlconnection-not-decompressing-gzip/42346308#42346308
            // dataSourceFactory.getDefaultRequestProperties().set("Accept-Encoding", AppConstants.ACCEPT_ENCODING_DEFAULT);
        }

        init {
            // The SABR init answer kept whole while new connections are slow: its connection is the first media chunk's then (see
            // AdaptiveReadTimeout#isConnectSlow)
            SabrExtractorInput.setInitReadPolicy { AdaptiveReadTimeout.isConnectSlow() }
        }
    }
}
