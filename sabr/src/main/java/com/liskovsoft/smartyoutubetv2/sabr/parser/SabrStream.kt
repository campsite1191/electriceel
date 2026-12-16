package com.liskovsoft.smartyoutubetv2.sabr.parser

import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.media3.datasource.HttpDataSource.HttpDataSourceException
import androidx.media3.extractor.ExtractorInput
import com.google.protobuf.InvalidProtocolBufferException
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.sharedutils.mylogger.Log
import com.liskovsoft.sharedutils.querystringparser.UrlQueryStringFactory
import com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions.BrokenPartError
import com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions.BrokenResponseError
import com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions.MediaSegmentMismatchError
import com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions.SabrProtocolError
import com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions.SabrStreamError
import com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions.UnknownPartError
import com.liskovsoft.smartyoutubetv2.sabr.parser.misc.Utils
import com.liskovsoft.smartyoutubetv2.sabr.parser.models.FormatSelector
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.FormatInitializedSabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.MediaSeekSabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.MediaSegmentDataSabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.MediaSegmentEndSabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.MediaSegmentInitSabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.PoTokenStatusSabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.PoTokenStatusSabrPart.PoTokenStatus
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.RefreshPlayerResponseSabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.SabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.results.ProcessFormatInitializationMetadataResult
import com.liskovsoft.smartyoutubetv2.sabr.parser.results.ProcessMediaEndResult
import com.liskovsoft.smartyoutubetv2.sabr.parser.results.ProcessMediaHeaderResult
import com.liskovsoft.smartyoutubetv2.sabr.parser.results.ProcessMediaResult
import com.liskovsoft.smartyoutubetv2.sabr.parser.results.ProcessStreamProtectionStatusResult
import com.liskovsoft.smartyoutubetv2.sabr.parser.ump.UMPDecoder
import com.liskovsoft.smartyoutubetv2.sabr.parser.ump.UMPPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.ump.UMPPartId
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.FormatInitializationMetadata
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.LiveMetadata
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.MediaHeader
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.NextRequestPolicy
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.ReloadPlayerResponse
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.SabrContextSendingPolicy
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.SabrContextUpdate
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.SabrError
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.SabrRedirect
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.SabrSeek
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.StreamProtectionStatus
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext.ClientInfo
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.util.HashSet
import java.util.Set

class SabrStream(
    @NonNull serverAbrStreamingUrl: String,
    @NonNull videoPlaybackUstreamerConfig: String,
    @NonNull clientInfo: ClientInfo,
    liveSegmentTargetDurationSec: Int,
    liveSegmentTargetDurationToleranceMs: Int,
    startTimeMs: Long,
    @Nullable `poToken`: String?,
    postLive: Boolean,
    @Nullable videoId: String?,
    durationMs: Long
) {
    private val decoder = UMPDecoder()
    private val processor = SabrProcessor(
        videoPlaybackUstreamerConfig,
        clientInfo,
        liveSegmentTargetDurationSec,
        liveSegmentTargetDurationToleranceMs,
        startTimeMs,
        poToken,
        postLive,
        videoId,
        durationMs
    )

    private var url: String = serverAbrStreamingUrl

    /**
     * The server's last word on the poToken, which each response has (see ProtectionStatusListener), null before the first
     */
    @Volatile
    private var protectionStatus: PoTokenStatus? = null

    /**
     * Media responses in a row that came with no media while the attestation was pending (see #onResponseEnd)
     */
    private var pendingResponsesWithoutMedia = 0

    /**
     * The NextRequestPolicy parts read so far: one read since a request was made came in its answer (see #getBackoffTimeMs, which is
     * the last one's)
     */
    @Volatile
    private var nextRequestPolicyCount = 0

    /**
     * The parts the response being read gave, the last PART_TRAIL_LENGTH of them (see #getPartTrail). On the loader's thread, as the
     * parts are read.
     */
    private val partTrailIds = IntArray(PART_TRAIL_LENGTH)
    private val partTrailSizes = IntArray(PART_TRAIL_LENGTH)
    private var partTrailCount = 0

    /**
     * Where the last part's header ended in its response, -1 before the first
     */
    private var partTrailPosition = -1L

    /**
     * The NextRequestPolicy count when the response being read began (see #hasResponsePolicy)
     */
    private var responseStartPolicyCount = 0

    /**
     * Of an init request's response, the parts read so far (see #getInitResponseParts), null for another's. On the loader's thread.
     */
    private var initResponseParts: StringBuilder? = null

    /**
     * Of an init request's response, the media parts read since the last other part: told as one (see #getInitResponseParts)
     */
    private var initResponseMediaParts = 0
    private var initResponseMediaBytes = 0L

    /**
     * Told each wait the server asks for (see NextRequestPolicy#getBackoffTimeMs), e.g. for the app's timing of video starts: one
     * under SabrExtractorInput's MIN_SWALLOW_BACKOFF_MS isn't waited, unless an init request's answer had no init segment (see
     * DefaultSabrChunkSource#maybeWaitForInit). On the loader's thread.
     */
    fun interface BackoffListener {
        fun onBackoff(backoffMs: Int)
    }

    /**
     * Told what the server makes of the poToken (see SabrProcessor#processStreamProtectionStatus), e.g. for the app's diagnostics:
     * a stream's first status, then each change. On the loader's thread.
     */
    fun interface ProtectionStatusListener {
        fun onProtectionStatus(@Nullable videoId: String?, status: PoTokenStatus)
    }

    /**
     * Told the URL the server sends the stream to from now on (see SabrRedirect), e.g. for the app to connect to its host ahead of the
     * next request, which otherwise opens a connection of its own. On the loader's thread, while the response that said so is read.
     */
    fun interface RedirectListener {
        /**
         * @param fromUrl the stream's URL before, null for none
         */
        fun onRedirect(@Nullable fromUrl: String?, toUrl: String)
    }

    private class NoSegmentsTracker {
        var consecutiveRequests = 0
        var timestampStarted = -1f
        var liveHeadSegmentStarted = -1

        fun reset() {
            consecutiveRequests = 0
            timestampStarted = -1f
            liveHeadSegmentStarted = -1
        }

        fun increment(liveHeadSegment: Int) {
            if (consecutiveRequests == 0) {
                timestampStarted = System.currentTimeMillis() * 1_000f
                liveHeadSegmentStarted = liveHeadSegment
            }
            consecutiveRequests += 1
        }
    }

    /**
     * The server's last word on the poToken, which each response has (see ProtectionStatusListener), null before the first
     */
    private val noNewSegmentsTracker: NoSegmentsTracker

    /**
     * The track's last request (see describeRequest), null for none yet
     */
    @Nullable
    private val videoId: String?

    /**
     * The URL's id: another broadcast's URL can't go on with this stream (see setUrl)
     */
    private var multiResult: MutableList<out SabrPart>? = null

    private var segmentItag = -1
    private var segmentSequenceNumber = -1L

    /**
     * The request being read is the init chunk's (see DefaultSabrChunkSource#newInitializationChunk): its response ends with the
     * init segment (see SabrExtractorInput)
     */
    @Volatile
    private var isInitRequest = false

    @Nullable
    @Volatile
    private var responseError: IOException? = null

    /**
     * The parts read before a broken response, told with it (see parse)
     */
    private val unknownPartTypes: MutableSet<Int> = HashSet()

    private var sqMismatchForwardCount = 0
    private var sqMismatchBacktrackCount = 0
    private var receivedNewSegments = false

    init {
        this.videoId = videoId

        // Whether we got any new (not consumed) segments in the request
        noNewSegmentsTracker = NoSegmentsTracker()
        unknownPartTypes.clear()

        sqMismatchBacktrackCount = 0
        sqMismatchForwardCount = 0
    }

    fun parse(extractorInput: ExtractorInput): SabrPart? {
        var result: SabrPart? = null

        try {
            while (result == null && (multiResult == null || multiResult!!.isEmpty())) {
                val part = nextKnownUMPPart(extractorInput)

                if (part == null) {
                    break
                }

                result = parsePart(part)

                if (result == null) {
                    multiResult = parseMultiPart(part)
                }
            }
        } catch (e: BrokenResponseError) {
            // Where in the response it went wrong, told with the error: a first part is a response that isn't UMP, a later one a read
            // that went out of step
            e.setPartTrail(getPartTrail())

            throw e
        }

        if (result is MediaSegmentDataSabrPart) {
            segmentItag = result.formatId.itag
            segmentSequenceNumber = result.sequenceNumber
        }

        return result ?: if (multiResult != null && !multiResult!!.isEmpty()) multiResult!!.removeAt(0) else null
    }

    /**
     * Itag of the segment whose media is being read, -1 before the first one.
     */
    fun getSegmentItag(): Int {
        return segmentItag
    }

    /**
     * Sequence number of the segment whose media is being read, -1 before the first one or for an init segment.
     */
    fun getSegmentSequenceNumber(): Long {
        return segmentSequenceNumber
    }

    /**
     * The connection broke in the middle of a response, which ended early with the media it had.
     */
    fun setResponseError(error: IOException) {
        responseError = error
    }

    /**
     * The connection error that ended a response early since the last call, null if none did.
     */
    @Nullable
    fun pollResponseError(): IOException? {
        val error = responseError
        responseError = null
        return error
    }

    fun reset() {
        noNewSegmentsTracker.reset()
    }

    /**
     * Another response is read before the last one was read to its end (a seek cancelled its chunk, see SabrExtractorInput#init): the
     * parts parsed from the last one and not taken yet aren't this one's
     */
    fun onNewResponse() {
        multiResult = null
    }

    /**
     * A response is read from its start (see SabrExtractorInput#init): the first segments of each format are its own from now on
     * (see getFirstSegmentStartMs)
     */
    fun onResponseStart() {
        processor.onResponseStart()
        responseStartPolicyCount = nextRequestPolicyCount
        initResponseParts = if (isInitRequest) StringBuilder() else null
        initResponseMediaParts = 0
        initResponseMediaBytes = 0
    }

    /**
     * A NextRequestPolicy came in the response being read: the cookie the next request sends, and the wait it asks for
     */
    fun hasResponsePolicy(): Boolean {
        return nextRequestPolicyCount != responseStartPolicyCount
    }

    /**
     * Of an init request's response, the parts read so far, e.g. "35:120 42:60 20:28(248/init) 21x1:1520 22:1 20:31(248/1201) 21x40:655360
     * 22:1": each part's id and size, a media header with its segment's itag and number ("init" for an init segment), and the media parts
     * in a row as their count and bytes. Null for another request's response.
     */
    @Nullable
    fun getInitResponseParts(): String? {
        val parts = initResponseParts

        if (parts == null) {
            return null
        }

        flushInitResponseMedia(parts)
        val text = parts.toString().trim()

        return if (parts.length >= MAX_INIT_RESPONSE_PARTS_LENGTH) "$text ..." else text
    }

    private fun appendInitResponsePart(partId: Int, size: Int) {
        val parts = initResponseParts

        if (parts == null) {
            return
        }

        // A segment's media comes in many parts: told as one
        if (partId == UMPPartId.MEDIA) {
            initResponseMediaParts++
            initResponseMediaBytes += size
            return
        }

        flushInitResponseMedia(parts)

        if (parts.length < MAX_INIT_RESPONSE_PARTS_LENGTH) {
            parts.append(' ').append(partId).append(':').append(size)
        }
    }

    private fun appendInitResponseSegment(mediaHeader: MediaHeader) {
        val parts = initResponseParts

        if (parts == null || parts.length >= MAX_INIT_RESPONSE_PARTS_LENGTH) {
            return
        }

        parts.append('(').append(mediaHeader.itag).append('/')

        if (mediaHeader.isInitSeg) {
            parts.append("init")
        } else if (mediaHeader.hasSequenceNumber()) {
            parts.append(mediaHeader.sequenceNumber)
        } else {
            parts.append('?')
        }

        parts.append(')')
    }

    private fun flushInitResponseMedia(parts: StringBuilder) {
        if (initResponseMediaParts == 0) {
            return
        }

        if (parts.length < MAX_INIT_RESPONSE_PARTS_LENGTH) {
            parts.append(' ').append(UMPPartId.MEDIA).append('x').append(initResponseMediaParts).append(':').append(initResponseMediaBytes)
        }

        initResponseMediaParts = 0
        initResponseMediaBytes = 0
    }

    /**
     * A live stream's media headers have no duration: it's estimated from the target duration (see SabrProcessor#processMediaHeader).
     * Known from the format info before the first response, whose live metadata says it too.
     */
    fun setLive(isLive: Boolean) {
        processor.setLive(isLive)
    }

    /**
     * Of the streams fetched again (see SabrManifest#refreshSession, #requestSessionRefresh): the requests from now on send it
     */
    fun setPoToken(@Nullable `poToken`: String?) {
        processor.setPoToken(poToken)
    }

    fun isLive(): Boolean {
        return processor.isLive()
    }

    /**
     * Of a live stream, the newest segment the server has (see LiveMetadata), -1 before it says
     */
    fun getLiveHeadSequenceNumber(): Long {
        return processor.getLiveHeadSequenceNumber()
    }

    fun reset(iTag: Int) {
        processor.reset(iTag)
    }

    fun getFormatSelector(): FormatSelector {
        return processor.getFormatSelector()
    }

    fun setFormatSelector(formatSelector: FormatSelector) {
        processor.setFormatSelector(formatSelector)
    }

    fun getSegmentStartTimeMs(iTag: Int): Long {
        return processor.getSegmentStartTimeMs(iTag)
    }

    /**
     * How far below the video's total duration (in ms) a seek target should be clamped when it would
     * otherwise land at/past the end (see DefaultSabrChunkSource.getAdjustedSeekPositionUs()).
     * Based on the same live-segment-target-duration estimate SabrProcessor uses for a segment's own duration.
     *
     *
     * Currently unused - the fixed constant in DefaultSabrChunkSource was consistently smaller
     * (safer) on tested content. Kept for future use.
     */
    fun getEndOfStreamSeekToleranceMs(): Long {
        return processor.getLiveSegmentTargetDurationSec() * 1_000L - processor.getLiveSegmentTargetDurationToleranceMs()
    }

    fun hasSegmentStartTime(iTag: Int): Boolean {
        return processor.hasSegmentStartTime(iTag)
    }

    fun getSegmentDurationMs(iTag: Int): Long {
        return processor.getSegmentDurationMs(iTag)
    }

    fun setInitRequest(isInitRequest: Boolean) {
        this.isInitRequest = isInitRequest
    }

    fun isInitRequest(): Boolean {
        return isInitRequest
    }

    fun getBackoffTimeMs(): Int {
        return processor.getBackoffTimeMs()
    }

    /**
     * The NextRequestPolicy parts read so far: compared with the count when a request was made, one came in its answer
     */
    fun getNextRequestPolicyCount(): Int {
        return nextRequestPolicyCount
    }

    fun getInitializedFormat(iTag: Int): MediaHeader? {
        return processor.getInitializedFormats()[iTag]
    }

    /**
     * See SabrProcessor#getResponseFirstHeader
     */
    @Nullable
    fun getResponseFirstHeader(iTag: Int): MediaHeader? {
        return processor.getResponseFirstHeader(iTag)
    }

    /**
     * Where the first media segment of the format in the response read last began, in the media's time (as
     * SabrProcessor#processMediaHeader reads it), -1 for a response that brought
     * none (a live stream's head wait, an answer with no media) or one whose header said no start. A response can bring several segments:
     * the last one's start isn't where the chunk began (see SabrProcessor#getResponseFirstHeader).
     */
    fun getFirstSegmentStartMs(iTag: Int): Long {
        return getStartMs(processor.getResponseFirstHeader(iTag))
    }

    /**
     * See SabrProcessor#getNewestLiveHeader
     */
    @Nullable
    fun getNewestLiveHeader(iTag: Int): MediaHeader? {
        return processor.getNewestLiveHeader(iTag)
    }

    fun createStreamerContext(): StreamerContext {
        return processor.createStreamerContext()
    }

    private fun parsePart(part: UMPPart): SabrPart? {
        when (part.partId) {
            UMPPartId.MEDIA_HEADER -> return processMediaHeader(part)
            UMPPartId.MEDIA -> return processMedia(part)
            UMPPartId.MEDIA_END -> return processMediaEnd(part)
            UMPPartId.STREAM_PROTECTION_STATUS -> return processStreamProtectionStatus(part)
            UMPPartId.SABR_REDIRECT -> {
                processSabrRedirect(part)
                return null
            }
            UMPPartId.FORMAT_INITIALIZATION_METADATA -> return processFormatInitializationMetadata(part)
            UMPPartId.NEXT_REQUEST_POLICY -> {
                processNextRequestPolicy(part)
                return null
            }
            UMPPartId.SABR_ERROR -> {
                processSabrError(part)
                return null
            }
            UMPPartId.SABR_CONTEXT_UPDATE -> {
                processSabrContextUpdate(part)
                return null
            }
            UMPPartId.SABR_CONTEXT_SENDING_POLICY -> {
                processSabrContextSendingPolicy(part)
                return null
            }
            UMPPartId.RELOAD_PLAYER_RESPONSE -> return processReloadPlayerResponse(part)
            UMPPartId.LIVE_METADATA,
            UMPPartId.SABR_SEEK -> return null // parts of their own (see parseMultiPart)
        }

        if (!contains(IGNORED_PARTS, part.partId)) {
            unknownPartTypes.add(part.partId)
        }

        Log.d(TAG, "Unhandled part type %s", part.partId)

        return null
    }

    private fun parseMultiPart(part: UMPPart): MutableList<out SabrPart>? {
        when (part.partId) {
            UMPPartId.LIVE_METADATA -> return processLiveMetadata(part)
            UMPPartId.SABR_SEEK -> return processSabrSeek(part)
        }

        return null
    }

    private fun processMediaHeader(part: UMPPart): MediaSegmentInitSabrPart? {
        val mediaHeader: MediaHeader

        try {
            mediaHeader = MediaHeader.parseFrom(part.toStream())
        } catch (e: IOException) {
            throw partError(e)
        }

        appendInitResponseSegment(mediaHeader)

        try {
            val result: ProcessMediaHeaderResult = processor.processMediaHeader(mediaHeader)

            return result.sabrPart
        } catch (e: MediaSegmentMismatchError) {
            // For livestreams, the server may not know the exact segment for a given player time.
            // For segments near stream head, it estimates using segment duration, which can cause off-by-one segment mismatches.
            // If a segment is much longer or shorter than expected, the server may return a segment ahead or behind.
            // In such cases, retry with an adjusted player time to resync.
            if (processor.isLive() && e.receivedSequenceNumber == e.expectedSequenceNumber - 1) {
                // The segment before the previous segment was possibly longer than expected.
                // Move the player time forward to try to adjust for this.;
                processor.setPlayerTimeMs(processor.getPlayerTimeMs() + processor.getLiveSegmentTargetDurationToleranceMs())
                sqMismatchForwardCount += 1
                return null
            } else if (processor.isLive() && e.receivedSequenceNumber == e.expectedSequenceNumber + 2) {
                // The previous segment was possibly shorter than expected
                // Move the player time backwards to try to adjust for this.
                processor.setPlayerTimeMs(Math.max(0L, processor.getPlayerTimeMs() - processor.getLiveSegmentTargetDurationToleranceMs()))
                sqMismatchBacktrackCount += 1
                return null
            }

            throw e
        }
    }

    private fun processMedia(part: UMPPart): MediaSegmentDataSabrPart? {
        try {
            val position = part.data.getPosition()
            val headerId = decoder.readVarInt(part.data)
            val offset = part.data.getPosition() - position
            val contentLength = part.size - offset.toInt()

            val result: ProcessMediaResult = processor.processMedia(headerId, contentLength, part.data)

            return result.sabrPart
        } catch (e: IOException) {
            throw IllegalStateException(e)
        } catch (e: InterruptedException) {
            throw IllegalStateException(e)
        }
    }

    private fun processMediaEnd(part: UMPPart): MediaSegmentEndSabrPart? {
        try {
            val headerId = decoder.readVarInt(part.data)
            Log.d(TAG, "Header ID: %s", headerId)

            val result: ProcessMediaEndResult = processor.processMediaEnd(headerId)

            if (result.isNewSegment) {
                receivedNewSegments = true
            }

            return result.sabrPart
        } catch (e: IOException) {
            throw IllegalStateException(e)
        } catch (e: InterruptedException) {
            throw IllegalStateException(e)
        }
    }

    private fun processStreamProtectionStatus(part: UMPPart): PoTokenStatusSabrPart? {
        val sps: StreamProtectionStatus

        try {
            sps = StreamProtectionStatus.parseFrom(part.toStream())
        } catch (e: IOException) {
            throw partError(e)
        }

        Log.d(TAG, "Process StreamProtectionStatus: %s", sps)
        val result: ProcessStreamProtectionStatusResult = processor.processStreamProtectionStatus(sps)
        val sabrPart = result.sabrPart
        val listener = protectionStatusListener

        // Each response has it: told once, then when it changes
        if (sabrPart != null && sabrPart.status != protectionStatus) {
            protectionStatus = sabrPart.status

            if (listener != null) {
                listener.onProtectionStatus(videoId, sabrPart.status)
            }
        }

        return sabrPart
    }

    /**
     * A media request's response was read to its end (see SabrExtractorInput). With the poToken's attestation pending, the server
     * sends a minute of the video (its grace period), then answers each request at once with no media: the player stalled at
     * 0:59 and the same client's reload froze there (51AQC7FS, BQ0MY38T). A live stream's response has none while the
     * segment asked for doesn't exist yet (see DefaultSabrChunkSource#maybeWaitForLiveSegment).
     *
     * @param hasMedia a media segment came in it
     * @return the poToken's status when the server withholds the media for it: pending, with no media in the last
     * MAX_PENDING_RESPONSES_WITHOUT_MEDIA responses. Null otherwise.
     */
    @Nullable
    fun onResponseEnd(hasMedia: Boolean): PoTokenStatus? {
        val status = protectionStatus
        val isPending = status == PoTokenStatus.PENDING || status == PoTokenStatus.PENDING_MISSING

        if (hasMedia || !isPending || isLive()) {
            pendingResponsesWithoutMedia = 0
            return null
        }

        pendingResponsesWithoutMedia++

        return if (pendingResponsesWithoutMedia >= MAX_PENDING_RESPONSES_WITHOUT_MEDIA) status else null
    }

    private fun processSabrRedirect(part: UMPPart) {
        val sabrRedirect: SabrRedirect

        try {
            sabrRedirect = SabrRedirect.parseFrom(part.toStream())
        } catch (e: IOException) {
            throw partError(e)
        }

        Log.d(TAG, "Process SabrRedirect: %s", sabrRedirect)

        if (!sabrRedirect.hasRedirectUrl()) {
            Log.d(TAG, "Server requested to redirect to an invalid URL")
            return
        }

        val fromUrl = url
        setUrl(sabrRedirect.redirectUrl)
        val listener = redirectListener

        if (listener != null) {
            try {
                listener.onRedirect(fromUrl, url)
            } catch (e: RuntimeException) {
                // The stream goes on without it
                Log.e(TAG, "Redirect listener failed: %s", e.message)
            }
        }
    }

    private fun processFormatInitializationMetadata(part: UMPPart): FormatInitializedSabrPart? {
        val fmtInitMetadata: FormatInitializationMetadata

        try {
            fmtInitMetadata = FormatInitializationMetadata.parseFrom(part.toStream())
        } catch (e: IOException) {
            throw partError(e)
        }

        Log.d(TAG, "Process FormatInitializationMetadata: %s", fmtInitMetadata)
        val result: ProcessFormatInitializationMetadataResult = processor.processFormatInitializationMetadata(fmtInitMetadata)

        return result.sabrPart
    }

    private fun processNextRequestPolicy(part: UMPPart) {
        val nextRequestPolicy: NextRequestPolicy

        try {
            nextRequestPolicy = NextRequestPolicy.parseFrom(part.toStream())
        } catch (e: IOException) {
            throw partError(e)
        }

        Log.d(TAG, "Process NextRequestPolicy: %s", nextRequestPolicy)
        processor.processNextRequestPolicy(nextRequestPolicy)
        nextRequestPolicyCount++
        val listener = backoffListener

        if (listener != null && nextRequestPolicy.backoffTimeMs > 0) {
            listener.onBackoff(nextRequestPolicy.backoffTimeMs)
        }
    }

    private fun processSabrError(part: UMPPart) {
        val sabrError: SabrError

        try {
            sabrError = SabrError.parseFrom(part.toStream())
        } catch (e: IOException) {
            throw partError(e)
        }

        Log.d(TAG, "Process SabrError: %s", sabrError)
        throw SabrProtocolError(sabrError)
    }

    private fun processSabrContextUpdate(part: UMPPart) {
        val sabrCtxUpdate: SabrContextUpdate

        try {
            sabrCtxUpdate = SabrContextUpdate.parseFrom(part.toStream())
        } catch (e: IOException) {
            throw partError(e)
        }

        Log.d(TAG, "Process SabrContextUpdate: %s", sabrCtxUpdate)
        processor.processSabrContextUpdate(sabrCtxUpdate)
    }

    private fun processSabrContextSendingPolicy(part: UMPPart) {
        val sabrCtxSendingPolicy: SabrContextSendingPolicy

        try {
            sabrCtxSendingPolicy = SabrContextSendingPolicy.parseFrom(part.toStream())
        } catch (e: IOException) {
            throw partError(e)
        }

        Log.d(TAG, "Process SabrContextSendingPolicy: %s", sabrCtxSendingPolicy)
        processor.processSabrContextSendingPolicy(sabrCtxSendingPolicy)
    }

    /**
     * Request to reload initial player info with a reload token.<br></br>
     * Player info url: **www.youtube.com/youtubei/v1/player**
     */
    private fun processReloadPlayerResponse(part: UMPPart): RefreshPlayerResponseSabrPart {
        val reloadPlayerResponse: ReloadPlayerResponse

        try {
            reloadPlayerResponse = ReloadPlayerResponse.parseFrom(part.toStream())
        } catch (e: IOException) {
            throw partError(e)
        }

        Log.d(TAG, "Process ReloadPlayerResponse: %s", reloadPlayerResponse)
        return RefreshPlayerResponseSabrPart(
            RefreshPlayerResponseSabrPart.Reason.SABR_RELOAD_PLAYER_RESPONSE,
            if (reloadPlayerResponse.hasReloadPlaybackParams() && reloadPlayerResponse.reloadPlaybackParams.hasToken())
                reloadPlayerResponse.reloadPlaybackParams.token else null
        )
    }

    private fun processLiveMetadata(part: UMPPart): MutableList<MediaSeekSabrPart> {
        val liveMetadata: LiveMetadata

        try {
            liveMetadata = LiveMetadata.parseFrom(part.toStream())
        } catch (e: IOException) {
            throw partError(e)
        }

        Log.d(TAG, "Process LiveMetadata: %s", liveMetadata)
        return processor.processLiveMetadata(liveMetadata).seekSabrParts
    }

    private fun processSabrSeek(part: UMPPart): MutableList<MediaSeekSabrPart> {
        val sabrSeek: SabrSeek

        try {
            sabrSeek = SabrSeek.parseFrom(part.toStream())
        } catch (e: IOException) {
            throw partError(e)
        }

        Log.d(TAG, "Process SabrSeek: %s", sabrSeek)
        return processor.processSabrSeek(sabrSeek).seekSabrParts
    }

    private fun nextKnownUMPPart(@NonNull extractorInput: ExtractorInput): UMPPart? {
        while (true) {
            val part = decoder.decode(extractorInput)

            if (part == null) {
                Log.d(TAG, "The UMP stream is ended.")
                return null
            }

            rememberPart(part)

            // Normal reading: 47, 58. 52, 53, 42, 35, 20, 21, 22, 20...
            if (contains(KNOWN_PARTS, part.partId)) {
                Log.d(TAG, "Found known part: id=%s, size=%s, position=%s", part.partId, part.size, part.data.getPosition())
                return part
            } else {
                val msg = String.format("Unknown part encountered: id=%s, size=%s, position=%s", part.partId, part.size, part.data.getPosition())
                if (part.partId > 100) {
                    // With what came after its header: a UMP part's, or another kind of response's (e.g. a page)
                    throw UnknownPartError(msg + ", then " + peekHex(part))
                }

                Log.e(TAG, msg)
                part.skip() // an essential part to continue reading
            }

            // Debug
            //Log.e(TAG, "Unknown part encountered. id: %s, size: %s, position: %s", part.partId, part.size, part.data.getPosition());
            //part.skip(); // an essential part to continue reading
        }
    }

    private fun rememberPart(part: UMPPart) {
        val position = part.data.getPosition()

        // Where the response is read to, past the last part's within a response (its header and payload come between): not past it is
        // another response's first part
        if (position <= partTrailPosition) {
            partTrailCount = 0
        }

        partTrailPosition = position
        partTrailIds[partTrailCount % PART_TRAIL_LENGTH] = part.partId
        partTrailSizes[partTrailCount % PART_TRAIL_LENGTH] = part.size
        partTrailCount++
        appendInitResponsePart(part.partId, part.size)
    }

    /**
     * The parts of the response being read, the last PART_TRAIL_LENGTH of them oldest first, as "id:size", e.g. "35:12 20:1500": the
     * broken part is the last. Only itself for a response whose first part it was.
     */
    internal fun getPartTrail(): String {
        val trail = StringBuilder()

        for (i in Math.max(0, partTrailCount - PART_TRAIL_LENGTH) until partTrailCount) {
            if (trail.isNotEmpty()) {
                trail.append(' ')
            }

            trail.append(partTrailIds[i % PART_TRAIL_LENGTH]).append(':').append(partTrailSizes[i % PART_TRAIL_LENGTH])
        }

        return trail.toString()
    }

    fun getUrl(): String {
        return url
    }

    fun setServerAbrStreamingUrl(url: String) {
        setUrl(url)
    }

    /**
     * Whether the stream can go on at the URL: not a live stream's of another broadcast, which it would have to start again at
     */
    fun acceptsUrl(@Nullable url: String?): Boolean {
        if (!processor.isLive() || this.url == null) {
            return true
        }

        return url != null && Helpers.equals(UrlQueryStringFactory.parse(url).get("id"), UrlQueryStringFactory.parse(this.url).get("id"))
    }

    private fun setUrl(url: String) {
        Log.d(TAG, "New URL: %s", url)
        val newQueryString = UrlQueryStringFactory.parse(url)
        if (!acceptsUrl(url)) {
            val bc = UrlQueryStringFactory.parse(this.url).get("id")
            throw SabrStreamError(String.format("Broadcast ID changed from %s to %s. The download will need to be restarted.", bc, newQueryString.get("id")))
        }
        this.url = url
        if (Helpers.equals(newQueryString.get("source"), "yt_live_broadcast")) {
            processor.setLive(true)
        }
    }

    companion object {
        private val TAG = SabrStream::class.java.simpleName

        /**
         * Media responses in a row with no media while the poToken's attestation was pending: the server is withholding it (see
         * #onResponseEnd). Fewer is a response with none for another reason, e.g. a redirect.
         */
        private const val MAX_PENDING_RESPONSES_WITHOUT_MEDIA = 3

        /**
         * Of an unknown part, the bytes after its header told (see #peekHex)
         */
        private const val PEEKED_BYTES = 16

        /**
         * How many of the parts read last a broken response tells (see #getPartTrail)
         */
        private const val PART_TRAIL_LENGTH = 8

        /**
         * How long the parts of an init request's response are told (see #getInitResponseParts): past it, " ..."
         */
        private const val MAX_INIT_RESPONSE_PARTS_LENGTH = 600

        private val KNOWN_PARTS = intArrayOf(
            UMPPartId.MEDIA_HEADER,
            UMPPartId.MEDIA,
            UMPPartId.MEDIA_END,
            UMPPartId.STREAM_PROTECTION_STATUS,
            UMPPartId.SABR_REDIRECT,
            UMPPartId.FORMAT_INITIALIZATION_METADATA,
            UMPPartId.NEXT_REQUEST_POLICY,
            UMPPartId.LIVE_METADATA, // a live stream's head and seekable range, in each response
            UMPPartId.SABR_SEEK, // e.g. to a live stream's head, when the time asked for is out of its range
            UMPPartId.SABR_ERROR,
            UMPPartId.SABR_CONTEXT_UPDATE,
            UMPPartId.SABR_CONTEXT_SENDING_POLICY,
            UMPPartId.RELOAD_PLAYER_RESPONSE
            //UMPPartId.SNACKBAR_MESSAGE // ???
        )
        private val IGNORED_PARTS = intArrayOf(
            UMPPartId.REQUEST_IDENTIFIER,
            UMPPartId.REQUEST_CANCELLATION_POLICY,
            UMPPartId.PLAYBACK_START_POLICY,
            UMPPartId.ALLOWED_CACHED_FORMATS,
            UMPPartId.PAUSE_BW_SAMPLING_HINT,
            UMPPartId.START_BW_SAMPLING_HINT,
            UMPPartId.REQUEST_PIPELINING,
            UMPPartId.SELECTABLE_FORMATS,
            UMPPartId.PREWARM_CONNECTION
        )

        @Volatile
        private var backoffListener: BackoffListener? = null

        @JvmStatic
        fun setBackoffListener(@Nullable listener: BackoffListener?) {
            backoffListener = listener
        }

        @Volatile
        private var protectionStatusListener: ProtectionStatusListener? = null

        @JvmStatic
        fun setProtectionStatusListener(@Nullable listener: ProtectionStatusListener?) {
            protectionStatusListener = listener
        }

        @Volatile
        private var redirectListener: RedirectListener? = null

        @JvmStatic
        fun setRedirectListener(@Nullable listener: RedirectListener?) {
            redirectListener = listener
        }

        /**
         * The data source failed on the connection: an I/O error under it. An answer of the server (a response code, a content type)
         * has none, and an interrupted read is a canceled load. SABR wraps it in an IllegalStateException (see UMPDecoder).
         */
        @JvmStatic
        @Nullable
        fun getConnectionError(error: Throwable?): IOException? {
            var cause = error
            while (cause != null) {
                if (cause is HttpDataSourceException) {
                    val ioError = cause.cause
                    val canceled = ioError is InterruptedIOException && ioError !is SocketTimeoutException
                    return if (ioError is IOException && !canceled) cause else null
                }
                cause = cause.cause
            }

            return null
        }

        private fun getStartMs(@Nullable header: MediaHeader?): Long {
            if (header == null) {
                return -1
            }

            if (header.hasStartMs()) {
                return header.startMs
            }

            val timeRange = if (header.hasTimeRange()) header.timeRange else null

            return if (timeRange != null && timeRange.hasStartTicks() && timeRange.hasTimescale())
                Utils.ticksToMs(timeRange.startTicks, timeRange.timescale.toLong()) else -1
        }

        private fun contains(array: IntArray, value: Int): Boolean {
            for (num in array) {
                if (num == value) {
                    return true
                }
            }
            return false
        }

        /**
         * A part's payload that doesn't read as the protobuf its id says is a broken response (see BrokenPartError). Any other failure of
         * the read is the connection's, under the same wrapper as before.
         */
        private fun partError(e: IOException): IllegalStateException {
            return if (e is InvalidProtocolBufferException) BrokenPartError(e.toString(), e) else IllegalStateException(e)
        }

        /**
         * The first bytes after the part's header, in hex, e.g. "3c 21 44 4f": not read past (peeked, then put back)
         */
        private fun peekHex(part: UMPPart): String {
            val bytes = ByteArray(Math.max(0, Math.min(part.size, PEEKED_BYTES)))

            try {
                if (bytes.isEmpty() || !part.data.peekFully(bytes, 0, bytes.size, true)) {
                    return "no bytes"
                }
            } catch (e: IOException) {
                return "no bytes (" + e.javaClass.simpleName + ")"
            } finally {
                part.data.resetPeekPosition()
            }

            val result = StringBuilder()

            for (value in bytes) {
                if (result.isNotEmpty()) {
                    result.append(' ')
                }

                val unsigned = value.toInt() and 0xFF
                result.append(if (unsigned < 0x10) "0" else "").append(Integer.toHexString(unsigned))
            }

            return result.toString()
        }
    }
}
