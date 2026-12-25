package com.campsite1191.cove.media.sabr.parser

import android.util.Base64
import android.util.Log
import androidx.media3.extractor.ExtractorInput
import com.campsite1191.cove.media.sabr.parser.exceptions.SabrStreamError
import com.campsite1191.cove.media.sabr.parser.misc.Utils
import com.campsite1191.cove.media.sabr.parser.models.ConsumedRange
import com.campsite1191.cove.media.sabr.parser.models.FormatSelector
import com.campsite1191.cove.media.sabr.parser.models.Segment
import com.campsite1191.cove.media.sabr.parser.models.SelectedFormat
import com.campsite1191.cove.media.sabr.parser.parts.FormatInitializedSabrPart
import com.campsite1191.cove.media.sabr.parser.parts.MediaSeekSabrPart
import com.campsite1191.cove.media.sabr.parser.parts.MediaSegmentDataSabrPart
import com.campsite1191.cove.media.sabr.parser.parts.MediaSegmentEndSabrPart
import com.campsite1191.cove.media.sabr.parser.parts.MediaSegmentInitSabrPart
import com.campsite1191.cove.media.sabr.parser.parts.PoTokenStatusSabrPart
import com.campsite1191.cove.media.sabr.parser.parts.PoTokenStatusSabrPart.PoTokenStatus
import com.campsite1191.cove.media.sabr.parser.results.ProcessFormatInitializationMetadataResult
import com.campsite1191.cove.media.sabr.parser.results.ProcessLiveMetadataResult
import com.campsite1191.cove.media.sabr.parser.results.ProcessMediaEndResult
import com.campsite1191.cove.media.sabr.parser.results.ProcessMediaHeaderResult
import com.campsite1191.cove.media.sabr.parser.results.ProcessMediaResult
import com.campsite1191.cove.media.sabr.parser.results.ProcessSabrSeekResult
import com.campsite1191.cove.media.sabr.parser.results.ProcessStreamProtectionStatusResult
import com.campsite1191.cove.media.sabr.protos.misc.FormatId
import com.campsite1191.cove.media.sabr.protos.videostreaming.FormatInitializationMetadata
import com.campsite1191.cove.media.sabr.protos.videostreaming.LiveMetadata
import com.campsite1191.cove.media.sabr.protos.videostreaming.MediaHeader
import com.campsite1191.cove.media.sabr.protos.videostreaming.NextRequestPolicy
import com.campsite1191.cove.media.sabr.protos.videostreaming.SabrContextSendingPolicy
import com.campsite1191.cove.media.sabr.protos.videostreaming.SabrContextUpdate
import com.campsite1191.cove.media.sabr.protos.videostreaming.SabrSeek
import com.campsite1191.cove.media.sabr.protos.videostreaming.StreamProtectionStatus
import com.campsite1191.cove.media.sabr.protos.videostreaming.StreamProtectionStatus.Status
import com.campsite1191.cove.media.sabr.protos.videostreaming.StreamerContext
import com.campsite1191.cove.media.sabr.protos.videostreaming.StreamerContext.ClientInfo
import com.campsite1191.cove.media.sabr.protos.videostreaming.StreamerContext.SabrContext
import com.campsite1191.cove.media.sabr.protos.videostreaming.TimeRange
import com.campsite1191.cove.util.helpers.Helpers
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import okio.ByteString
import okio.ByteString.Companion.toByteString

class SabrProcessor(
    videoPlaybackUstreamerConfig: String,
    clientInfo: ClientInfo,
    liveSegmentTargetDurationSec: Int,
    liveSegmentTargetDurationToleranceMs: Int,
    playerTimeMs: Long,
    `poToken`: String?,
    postLive: Boolean,
    videoId: String?,
    durationMs: Long
) {
    private val videoPlaybackUstreamerConfig: String = videoPlaybackUstreamerConfig
    private val clientInfo: ClientInfo = clientInfo
    private var formatSelector: FormatSelector? = null
    private val liveSegmentTargetDurationToleranceMs: Int
    private val liveSegmentTargetDurationSec: Int
    private var playerTimeMs: Long

    /**
     * Replaced when the streams are fetched again (see SabrManifest#refreshSession, #requestSessionRefresh). Read on the loader's thread.
     */
    @Volatile
    private var attestation: String? = poToken

    private val postLive: Boolean = postLive
    private val videoId: String? = videoId
    private val durationMs: Long = durationMs
    private val partialSegments: MutableMap<Long, Segment> = HashMap()
    private val selectedFormats: MutableMap<String, SelectedFormat> = HashMap()
    private var streamProtectionStatus: Status? = null
    private var live: Boolean = false
    private var liveMetadata: LiveMetadata? = null // read on the playback thread too (see getLiveHeadSequenceNumber)

    @Volatile
    private var totalDurationMs: Long
    private var nextRequestPolicy: NextRequestPolicy? = null
    private val sabrContextUpdates: MutableMap<Int, SabrContextUpdate> = HashMap()
    private val sabrContextsToSend: MutableSet<Int> = HashSet()
    private val initializedFormats: MutableMap<Int, MediaHeader> = HashMap()

    /**
     * Of a live stream, the newest media segment's header of each format as soon as it's read, its media still to come, with its
     * start and duration (estimated when the header has none). Cleared by a reset (a seek). See getNewestLiveHeader.
     */
    private val newestLiveHeaders: MutableMap<Int, MediaHeader> = ConcurrentHashMap()

    /**
     * Of the response being read, the first media segment's header of each format that ended in it: a response can bring several
     * segments (0FGP15AC: a resume at 0:38 had its video chunk "from 0:42.5", its last segment's start). Cleared as a response begins
     * (see SabrStream#onResponseStart) and by a reset. See getResponseFirstHeader.
     */
    private val responseFirstHeaders: MutableMap<Int, MediaHeader> = ConcurrentHashMap()
    private val emptySelector = FormatSelector("ignore", true)

    init {
        this.liveSegmentTargetDurationSec = if (liveSegmentTargetDurationSec != NO_VALUE) liveSegmentTargetDurationSec else 5
        this.liveSegmentTargetDurationToleranceMs =
            if (liveSegmentTargetDurationToleranceMs != NO_VALUE) liveSegmentTargetDurationToleranceMs else 100
        if (this.liveSegmentTargetDurationToleranceMs >= (this.liveSegmentTargetDurationSec * 1_000) / 2) {
            throw IllegalArgumentException(
                "liveSegmentTargetDurationToleranceMs must be less than half of liveSegmentTargetDurationSec in milliseconds"
            )
        }
        this.playerTimeMs = if (playerTimeMs != NO_VALUE.toLong()) playerTimeMs else 0
        if (this.playerTimeMs < 0) {
            throw IllegalArgumentException("start_time_ms must be greater than or equal to 0")
        }

        totalDurationMs = NO_VALUE.toLong()
        initializeFormatSelector()
    }

    val playerTimeMsValue: Long get() = playerTimeMs

    fun updatePlayerTimeMs(playerTimeMs: Long) {
        this.playerTimeMs = playerTimeMs
    }

    private fun initializeFormatSelector() {
        if (formatSelector == null) {
            formatSelector = emptySelector
        }
    }

    fun processMediaHeader(mediaHeader: MediaHeader): ProcessMediaHeaderResult {
        val headerVideoId = mediaHeader.video_id
        if (headerVideoId != null && videoId != null && !Helpers.equals(headerVideoId, videoId)) {
            throw SabrStreamError(
                String.format("Received unexpected MediaHeader for video %s (expecting %s)", headerVideoId, videoId)
            )
        }

        val formatId = mediaHeader.format_id
            ?: throw SabrStreamError(String.format("FormatId not found in MediaHeader (media_header=%s)", mediaHeader))

        val initializedFormat = selectedFormats[formatId.toString()]

        if (initializedFormat == null) {
            throw SabrStreamError(String.format("Initialized format not found for %s", formatId))
        }

        if (mediaHeader.compression_algorithm != null) {
            // Unknown when this is used, but it is not supported currently
            throw SabrStreamError(String.format("Compression not supported in MediaHeader (media_header=%s)", mediaHeader))
        }

        val sequenceNumber = mediaHeader.sequence_number ?: NO_VALUE
        val isInitSegment = mediaHeader.is_init_seg == true

        if (sequenceNumber == NO_VALUE && !isInitSegment) {
            throw SabrStreamError(String.format("Sequence number not found in MediaHeader (media_header=%s)", mediaHeader))
        }

        initializedFormat.sequenceLmt = mediaHeader.sequence_lmt ?: NO_VALUE.toLong()

        val timeRange: TimeRange? = mediaHeader.time_range
        val timeRangeStartTicks = timeRange?.start_ticks
        val timeRangeTimescale = timeRange?.timescale
        val startMs = mediaHeader.start_ms ?: if (timeRangeStartTicks != null && timeRangeTimescale != null) {
            Utils.ticksToMs(timeRangeStartTicks, timeRangeTimescale.toLong())
        } else {
            0L
        }

        // Calculate duration of this segment
        // For videos, either duration_ms or time_range should be present
        // For live streams, calculate segment duration based on live metadata target segment duration
        val timeRangeDurationTicks = timeRange?.duration_ticks
        val actualDurationMs = mediaHeader.duration_ms ?: if (timeRangeDurationTicks != null && timeRangeTimescale != null) {
            Utils.ticksToMs(timeRangeDurationTicks, timeRangeTimescale.toLong())
        } else {
            NO_VALUE.toLong()
        }

        var estimatedDurationMs = NO_VALUE
        if (isLive()) {
            // Underestimate the duration of the segment slightly as
            // the real duration may be slightly shorter than the target duration.
            estimatedDurationMs = (liveSegmentTargetDurationSecValue * 1_000) - liveSegmentTargetDurationToleranceMsValue
        } else if (isInitSegment) {
            estimatedDurationMs = 0
        }

        val durationMs = if (actualDurationMs != NO_VALUE.toLong()) actualDurationMs else estimatedDurationMs.toLong()

        // Guard: Bail out if we cannot determine the duration, which we need to progress.
        if (durationMs == NO_VALUE.toLong()) {
            throw SabrStreamError(
                String.format("Cannot determine duration of segment %s (media_header=%s)", sequenceNumber, mediaHeader)
            )
        }

        // Known before its media: a live seek's prefetch goes on from it at once (initializedFormats has it only at its MEDIA_END)
        val hasStart = mediaHeader.start_ms != null || (timeRangeStartTicks != null && timeRangeTimescale != null)

        val itag = mediaHeader.itag ?: 0
        if (isLive() && !isInitSegment && hasStart) {
            newestLiveHeaders[itag] = mediaHeader.copy(
                start_ms = startMs,
                duration_ms = durationMs
            )
        }

        var estimatedContentLength = NO_VALUE.toLong()
        val bitrateBps = mediaHeader.bitrate_bps
        if (isLive() && mediaHeader.content_length == null && bitrateBps != null) {
            estimatedContentLength = Math.ceil(bitrateBps * (durationMs.toDouble() / 1_000)).toLong()
        }

        val segment = Segment(
            mediaHeader,
            formatId,
            isInitSegment,
            durationMs,
            mediaHeader.start_range ?: NO_VALUE.toLong(),
            sequenceNumber,
            mediaHeader.content_length ?: estimatedContentLength,
            estimatedContentLength != NO_VALUE.toLong(),
            startMs,
            initializedFormat,
            actualDurationMs == 0L || actualDurationMs == NO_VALUE.toLong(),
            initializedFormat.discard,
            mediaHeader.sequence_lmt ?: NO_VALUE.toLong()
        )

        partialSegments[Utils.toLong(mediaHeader.header_id ?: 0)] = segment

        val result = ProcessMediaHeaderResult()

        if (!segment.discard) {
            result.sabrPart = MediaSegmentInitSabrPart(
                segment.initializedFormat.formatSelector,
                segment.formatId,
                if (playerTimeMs > 0) playerTimeMs else NO_VALUE.toLong(),
                segment.sequenceNumber.toLong(),
                segment.initializedFormat.totalSegments,
                segment.durationMs,
                segment.durationEstimated,
                segment.startRange,
                segment.startMs,
                segment.isInitSegment,
                segment.contentLength,
                segment.contentLengthEstimated
            )
        }

        Log.d(TAG, String.format("Initialized Media Header %s for sequence %s. Segment: %s", Utils.toLong(mediaHeader.header_id ?: 0), sequenceNumber, segment))

        return result
    }

    @Throws(IOException::class, InterruptedException::class)
    fun processMedia(headerId: Long, contentLength: Int, data: ExtractorInput): ProcessMediaResult {
        val segment = partialSegments[headerId]
        if (segment == null) {
            Log.e(TAG, String.format("Header ID %s not found", headerId))
            throw SabrStreamError(String.format("Header ID %s not found in partial segments", headerId))
        }

        val segmentStartBytes = segment.receivedDataLength
        segment.receivedDataLength += contentLength

        val result = ProcessMediaResult()

        if (!segment.discard) {
            Log.d(TAG, String.format("processMedia: part created. contentLength: %s", contentLength))
            result.sabrPart = MediaSegmentDataSabrPart(
                segment.initializedFormat.formatSelector,
                segment.formatId,
                segment.sequenceNumber.toLong(),
                segment.isInitSegment,
                segment.initializedFormat.totalSegments,
                segment.startMs,
                data,
                contentLength,
                segmentStartBytes
            )
        } else {
            Log.d(TAG, String.format("processMedia: part discarded. contentLength: %s, itag: %s", contentLength, segment.formatId.itag ?: 0))
            data.skipFully(contentLength)
        }

        return result
    }

    fun processMediaEnd(headerId: Long): ProcessMediaEndResult {
        val segment = partialSegments.remove(headerId)
        if (segment == null) {
            Log.e(TAG, String.format("Header ID %s not found", headerId))
            throw SabrStreamError(String.format("Header ID %s not found in partial segments", headerId))
        }

        if (segment.mediaHeader.is_init_seg != true) {
            var mediaHeader = segment.mediaHeader

            // A live segment's header has no duration: the estimate is kept (see processMediaHeader), or the next request asks for the
            // time this segment starts at (see getSegmentStartTimeMs)
            if (isLive() && mediaHeader.duration_ms == null && segment.durationMs > 0) {
                mediaHeader = mediaHeader.copy(duration_ms = segment.durationMs)
            }

            val itag = mediaHeader.itag ?: 0
            initializedFormats[itag] = mediaHeader

            if (!responseFirstHeaders.containsKey(itag)) {
                responseFirstHeaders[itag] = mediaHeader
            }
        }

        Log.d(TAG, String.format("MediaEnd for %s (sequence %s, data length = %s)", segment.formatId, segment.sequenceNumber, segment.receivedDataLength))

        val result = ProcessMediaEndResult()

        // Return the segment here instead of during MEDIA part(s) because:
        // 1. We can validate that we received the correct data length
        // 2. In the case of a retry during segment media, the partial data is not sent to the consumer
        if (!segment.discard) {
            // This needs to be yielded AFTER we have processed the segment
            // So the consumer can see the updated consumed ranges and use them for e.g. syncing between concurrent streams
            result.sabrPart = MediaSegmentEndSabrPart(
                segment.initializedFormat.formatSelector,
                segment.formatId,
                segment.sequenceNumber.toLong(),
                segment.isInitSegment,
                segment.initializedFormat.totalSegments,
                segment.startMs,
                segment.durationMs
            )
        } else {
            Log.d(TAG, String.format("Discarding media for %s", segment.initializedFormat.formatId))
        }

        if (segment.isInitSegment) {
            segment.initializedFormat.initSegment = segment
            // Do not create a consumed range for init segments
            return result
        }

        if (segment.initializedFormat.currentSegment != null && isLive()) {
            val previousSegment = requireNotNull(segment.initializedFormat.currentSegment)
            Log.d(
                TAG,
                String.format(
                    "Previous segment %s for format %s " +
                        "estimated duration difference from this segment (%s): %sms",
                    previousSegment.sequenceNumber,
                    segment.formatId,
                    segment.sequenceNumber,
                    segment.startMs - (previousSegment.startMs + previousSegment.durationMs)
                )
            )
        }

        segment.initializedFormat.currentSegment = segment

        // Try to find a consumed range for this segment in sequence
        val consumedRange: ConsumedRange? = segment.initializedFormat.consumedRanges.firstOrNull { cr ->
            cr.endSequenceNumber == segment.sequenceNumber - 1
        }

        if (consumedRange == null) {
            // Create a new consumed range starting from this segment
            segment.initializedFormat.consumedRanges.add(
                ConsumedRange(
                    segment.startMs,
                    segment.durationMs,
                    segment.sequenceNumber,
                    segment.sequenceNumber
                )
            )
            Log.d(TAG, String.format("Created new consumed range for %s %s", segment.initializedFormat.formatId, segment.initializedFormat.consumedRanges[segment.initializedFormat.consumedRanges.size - 1]))
            return result
        }

        // Update the existing consumed range to include this segment
        consumedRange.endSequenceNumber = segment.sequenceNumber
        consumedRange.durationMs = (segment.startMs - consumedRange.startTimeMs) + segment.durationMs

        // TODO: Conduct a seek on consumed ranges

        return result
    }

    fun processStreamProtectionStatus(streamProtectionStatus: StreamProtectionStatus): ProcessStreamProtectionStatusResult {
        this.streamProtectionStatus = streamProtectionStatus.status
        val status = streamProtectionStatus.status
        val attestation = this.attestation
        var resultStatus: PoTokenStatus? = null

        if (status == Status.OK) {
            resultStatus = if (attestation != null) PoTokenStatus.OK else PoTokenStatus.NOT_REQUIRED
        } else if (status == Status.ATTESTATION_PENDING) {
            resultStatus = if (attestation != null) PoTokenStatus.PENDING else PoTokenStatus.PENDING_MISSING
        } else if (status == Status.ATTESTATION_REQUIRED) {
            resultStatus = if (attestation != null) PoTokenStatus.INVALID else PoTokenStatus.MISSING
        } else {
            Log.w(TAG, String.format("Received an unknown StreamProtectionStatus: %s", streamProtectionStatus))
        }

        val result = ProcessStreamProtectionStatusResult()

        if (resultStatus != null) {
            result.sabrPart = PoTokenStatusSabrPart(resultStatus)
        }

        return result
    }

    fun processFormatInitializationMetadata(formatInitMetadata: FormatInitializationMetadata): ProcessFormatInitializationMetadataResult {
        val result = ProcessFormatInitializationMetadataResult()

        val formatId = formatInitMetadata.format_id
        if (formatId != null && selectedFormats.containsKey(formatId.toString())) {
            Log.d(TAG, String.format("Format %s already initialized", formatId))
            return result
        }

        val metadataVideoId = formatInitMetadata.video_id
        if (metadataVideoId != null && videoId != null && metadataVideoId != videoId) {
            throw SabrStreamError(
                String.format(
                    "Received unexpected Format Initialization Metadata for video" +
                        "  %s (expecting %s)",
                    metadataVideoId,
                    videoId
                )
            )
        }

        val formatSelector = matchFormatSelector(formatInitMetadata)

        if (formatSelector == null) {
            // Should not happen. If we ignored the format the server may refuse to send us any more data
            throw SabrStreamError(
                String.format("Received format %s but it does not match any format selector", formatId)
            )
        }

        // Guard: Check if the format selector is already in use by another initialized format.
        // This can happen when the server changes the format to use (e.g. changing quality).
        //
        // Changing a format will require adding some logic to handle inactive formats.
        // Given we only provide one FormatId currently, and this should not occur in this case,
        // we will mark this as not currently supported and bail.
        for (selectedFormat in selectedFormats.values) {
            if (selectedFormat.formatSelector === formatSelector && !formatSelector.isDiscardMedia()) {
                throw SabrStreamError("Server changed format. Changing formats is not currently supported")
            }
        }

        val durationMs = Utils.ticksToMs(
            formatInitMetadata.duration_units ?: -1L,
            formatInitMetadata.duration_timescale ?: -1L
        )

        var totalSegments = formatInitMetadata.end_segment_number ?: -1L
        val liveMetadata = this.liveMetadata

        if (totalSegments == -1L && liveMetadata?.head_sequence_number != null) {
            totalSegments = liveMetadata.head_sequence_number.toLong()
        }

        val endTimeMs = formatInitMetadata.end_time_ms ?: -1L
        val initializedFormat = SelectedFormat(
            formatId,
            durationMs,
            endTimeMs,
            formatInitMetadata.mime_type,
            metadataVideoId,
            formatSelector,
            totalSegments,
            formatSelector.isDiscardMedia()
        )

        totalDurationMs = Math.max(
            if (totalDurationMs != -1L) totalDurationMs else 0,
            Math.max(
                if (endTimeMs != -1L) endTimeMs else 0,
                if (durationMs != -1L) durationMs else 0
            )
        )

        if (initializedFormat.discard) {
            // Mark the entire format as buffered into oblivion if we plan to discard all media.
            // This stops the server sending us any more data for this format.
            // Note: Using JS_MAX_SAFE_INTEGER but could use any maximum value as long as the server accepts it.
            initializedFormat.consumedRanges.clear()
            initializedFormat.consumedRanges.add(
                ConsumedRange(
                    0,
                    Integer.MAX_VALUE.toLong(), // ((long) Math.pow(2, 53)) - 1
                    0,
                    Integer.MAX_VALUE // ((long) Math.pow(2, 53)) - 1
                )
            )
        }

        if (formatId != null) {
            selectedFormats[formatId.toString()] = initializedFormat
            Log.d(TAG, String.format("Initialized Format: %s", initializedFormat.formatId))
        }

        if (!initializedFormat.discard) {
            result.sabrPart = FormatInitializedSabrPart(
                formatId ?: FormatId(),
                formatSelector,
                endTimeMs
            )
        }

        return result
    }

    fun processNextRequestPolicy(nextRequestPolicy: NextRequestPolicy) {
        this.nextRequestPolicy = nextRequestPolicy
        Log.d(TAG, String.format("Registered new NextRequestPolicy: %s", nextRequestPolicy))
    }

    fun processLiveMetadata(liveMetadata: LiveMetadata): ProcessLiveMetadataResult {
        this.liveMetadata = liveMetadata

        liveMetadata.head_sequence_time_ms?.let {
            totalDurationMs = it
        }

        // If we have a head sequence number, we need to update the total sequences for each initialized format
        // For livestreams, it is not available in the format initialization metadata
        liveMetadata.head_sequence_number?.let { headSequenceNumber ->
            for (izf in selectedFormats.values) {
                izf.totalSegments = headSequenceNumber.toLong()
            }
        }

        val result = ProcessLiveMetadataResult()

        // If the current player time is less than the min dvr time, simulate a server seek to the min dvr time.
        // The server SHOULD send us a SABR_SEEK part in this case, but it does not always happen (e.g. ANDROID_VR)
        // The server SHOULD NOT send us segments before the min dvr time, so we should assume that the player time is correct.
        val minSeekableTimescale = liveMetadata.min_seekable_timescale
        val minSeekableTimeMs = Utils.ticksToMs(
            liveMetadata.min_seekable_time_ticks ?: -1L,
            if (minSeekableTimescale != null) minSeekableTimescale.toLong() else -1L
        )
        if (minSeekableTimeMs != -1L && playerTimeMs > 0 && playerTimeMs < minSeekableTimeMs) {
            Log.d(TAG, String.format("Player time %s is less than min seekable time %s, simulating server seek", playerTimeMs, minSeekableTimeMs))
            playerTimeMs = minSeekableTimeMs
            for (izf in selectedFormats.values) {
                izf.currentSegment = null // Clear the current segment as we expect segments to no longer be in order.
                result.seekSabrParts.add(
                    MediaSeekSabrPart(
                        MediaSeekSabrPart.Reason.SERVER_SEEK,
                        requireNotNull(izf.formatId),
                        izf.formatSelector
                    )
                )
            }
        }

        return result
    }

    fun processSabrSeek(sabrSeek: SabrSeek): ProcessSabrSeekResult {
        val seekTimescale = sabrSeek.seek_media_timescale
        val seekTo = Utils.ticksToMs(
            sabrSeek.seek_media_time ?: -1L,
            if (seekTimescale != null) seekTimescale.toLong() else -1L
        )
        if (seekTo == -1L) {
            throw SabrStreamError(String.format("Server sent a SabrSeek part that is missing required seek data: %s", sabrSeek))
        }
        Log.d(TAG, String.format("Seeking to %sms", seekTo))
        playerTimeMs = seekTo

        val result = ProcessSabrSeekResult()

        // Clear latest segment of each initialized format
        // as we expect them to no longer be in order.
        for (initializedFormat in selectedFormats.values) {
            initializedFormat.currentSegment = null
            result.seekSabrParts.add(
                MediaSeekSabrPart(
                    MediaSeekSabrPart.Reason.SERVER_SEEK,
                    requireNotNull(initializedFormat.formatId),
                    initializedFormat.formatSelector
                )
            )
        }
        return result
    }

    fun processSabrContextUpdate(sabrCtxUpdate: SabrContextUpdate) {
        val type = sabrCtxUpdate.type
        val writePolicy = sabrCtxUpdate.write_policy
        if (type == null || sabrCtxUpdate.value_ == null || writePolicy == null) {
            Log.w(TAG, "Received an invalid SabrContextUpdate, ignoring")
            return
        }

        if (writePolicy == SabrContextUpdate.SabrContextWritePolicy.SABR_CONTEXT_WRITE_POLICY_KEEP_EXISTING &&
            sabrContextUpdates.containsKey(type)
        ) {
            Log.d(
                TAG,
                "Received a SABR Context Update with write_policy=KEEP_EXISTING" +
                    " matching an existing SABR Context Update. Ignoring update"
            )
            return
        }

        Log.w(
            TAG,
            "Received a SABR Context Update. YouTube is likely trying to force ads on the client. " +
                "This may cause issues with playback."
        )

        sabrContextUpdates[type] = sabrCtxUpdate
        if (sabrCtxUpdate.send_by_default == true) {
            sabrContextsToSend.add(type)
        }
        Log.d(TAG, String.format("Registered SabrContextUpdate %s", sabrCtxUpdate))
    }

    fun processSabrContextSendingPolicy(sabrCtxSendingPolicy: SabrContextSendingPolicy) {
        for (startType in sabrCtxSendingPolicy.start_policy) {
            if (!sabrContextsToSend.contains(startType)) {
                Log.d(TAG, String.format("Server requested to enable SABR Context Update for type %s", startType))
                sabrContextsToSend.add(startType)
            }
        }

        for (stopType in sabrCtxSendingPolicy.stop_policy) {
            if (!sabrContextsToSend.contains(stopType)) {
                Log.d(TAG, String.format("Server requested to disable SABR Context Update for type %s", stopType))
                sabrContextsToSend.remove(stopType)
            }
        }

        for (discardType in sabrCtxSendingPolicy.discard_policy) {
            if (!sabrContextsToSend.contains(discardType)) {
                Log.d(TAG, String.format("Server requested to discard SABR Context Update for type %s", discardType))
                sabrContextUpdates.remove(discardType)
            }
        }
    }

    fun isLive(): Boolean = liveMetadata != null || live

    val liveHeadSequenceNumber: Long get() {
        val metadata = liveMetadata
        return metadata?.head_sequence_number?.toLong() ?: -1
    }

    fun updateLive(live: Boolean) {
        this.live = live
    }

    /**
     * Of the streams fetched again (see SabrManifest#refreshSession, #requestSessionRefresh): the requests from now on send it
     */
    fun updatePoToken(`poToken`: String?) {
        attestation = poToken
    }

    val liveSegmentTargetDurationToleranceMsValue: Int get() = liveSegmentTargetDurationToleranceMs

    val liveSegmentTargetDurationSecValue: Int get() = liveSegmentTargetDurationSec

    fun getSegmentStartTimeMs(iTag: Int): Long {
        val mediaHeader = initializedFormats[iTag]
        val startMs = mediaHeader?.start_ms

        if (startMs == null || startMs == -1L) {
            return 0
        }

        return startMs + (mediaHeader.duration_ms ?: 0L)
    }

    /**
     * False until a media segment is received for the format (or after [reset]).
     */
    fun hasSegmentStartTime(iTag: Int): Boolean {
        val mediaHeader = initializedFormats[iTag]

        return mediaHeader?.start_ms != null && mediaHeader.start_ms != -1L
    }

    fun getSegmentDurationMs(iTag: Int): Long = initializedFormats[iTag]?.duration_ms ?: 0L

    val backoffTimeMsValue: Int get() = nextRequestPolicy?.backoff_time_ms ?: 0

    fun createStreamerContext(): StreamerContext {
        val attestation = this.attestation
        return StreamerContext(
            playback_cookie = nextRequestPolicy?.playback_cookie?.encodeByteString() ?: ByteString.EMPTY,
            client_info = clientInfo,
            sabr_contexts = createSabrContexts(),
            unsent_sabr_contexts = createUnsentSabrContexts(),
            po_token = if (!attestation.isNullOrEmpty()) {
                Base64.decode(attestation, Base64.URL_SAFE).toByteString()
            } else {
                null
            }
        )
    }

    private fun createSabrContexts(): MutableList<SabrContext> {
        val result = ArrayList<SabrContext>()

        for (context in sabrContextUpdates.values) {
            val type = context.type ?: continue
            if (sabrContextsToSend.contains(type)) {
                result.add(
                    SabrContext(
                        type = type,
                        value_ = context.value_ ?: ByteString.EMPTY
                    )
                )
            }
        }

        return result
    }

    private fun createUnsentSabrContexts(): MutableList<Int> {
        val result = ArrayList<Int>()

        for (contextType in sabrContextsToSend) {
            if (!sabrContextUpdates.containsKey(contextType)) {
                result.add(contextType)
            }
        }

        return result
    }

    private fun matchFormatSelector(formatInitMetadata: FormatInitializationMetadata): FormatSelector? {
        val formatSelector = this.formatSelector

        if (formatSelector == null) {
            return null
        }

        if (formatSelector.match(formatInitMetadata.format_id ?: FormatId(), formatInitMetadata.mime_type)) {
            return formatSelector
        }

        // Some SABR responses contain initialization data for the other enabled
        // track even when this chunk source requested only audio or only video.
        // Keep the server informed that the format was consumed, but do not pass
        // cross-track media to this source's extractor.
        return emptySelector
    }

    val formatSelectorValue: FormatSelector get() = requireNotNull(formatSelector)

    fun updateFormatSelector(formatSelector: FormatSelector) {
        this.formatSelector = formatSelector
        initializeFormatSelector()
    }

    val initializedFormatsValue: MutableMap<Int, MediaHeader> get() = initializedFormats

    /**
     * Of a live stream, the newest media segment's header read for the format since the last reset, its media maybe still to come;
     * null for none
     */
    fun getNewestLiveHeader(iTag: Int): MediaHeader? = newestLiveHeaders[iTag]

    /**
     * Of the response being read (or the last one read), the first media segment's header of the format that ended in it; null for none
     */
    fun getResponseFirstHeader(iTag: Int): MediaHeader? = responseFirstHeaders[iTag]

    fun onResponseStart() {
        responseFirstHeaders.clear()
    }

    fun reset(iTag: Int) {
        newestLiveHeaders.remove(iTag)
        responseFirstHeaders.remove(iTag)
        val mediaHeader = initializedFormats[iTag]

        if (mediaHeader != null) {
            initializedFormats[iTag] = mediaHeader.copy(
                start_ms = -1L,
                sequence_number = 0
            )
        }
    }

    companion object {
        private val TAG = SabrProcessor::class.java.simpleName
        private const val NO_VALUE = -1
    }
}
