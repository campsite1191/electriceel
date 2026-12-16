package com.liskovsoft.smartyoutubetv2.sabr.parser

import android.util.Base64
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.media3.extractor.ExtractorInput
import com.google.protobuf.ByteString
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.sharedutils.mylogger.Log
import com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions.SabrStreamError
import com.liskovsoft.smartyoutubetv2.sabr.parser.misc.Utils
import com.liskovsoft.smartyoutubetv2.sabr.parser.models.ConsumedRange
import com.liskovsoft.smartyoutubetv2.sabr.parser.models.FormatSelector
import com.liskovsoft.smartyoutubetv2.sabr.parser.models.Segment
import com.liskovsoft.smartyoutubetv2.sabr.parser.models.SelectedFormat
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.FormatInitializedSabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.MediaSeekSabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.MediaSegmentDataSabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.MediaSegmentEndSabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.MediaSegmentInitSabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.PoTokenStatusSabrPart
import com.liskovsoft.smartyoutubetv2.sabr.parser.parts.PoTokenStatusSabrPart.PoTokenStatus
import com.liskovsoft.smartyoutubetv2.sabr.parser.results.ProcessFormatInitializationMetadataResult
import com.liskovsoft.smartyoutubetv2.sabr.parser.results.ProcessLiveMetadataResult
import com.liskovsoft.smartyoutubetv2.sabr.parser.results.ProcessMediaEndResult
import com.liskovsoft.smartyoutubetv2.sabr.parser.results.ProcessMediaHeaderResult
import com.liskovsoft.smartyoutubetv2.sabr.parser.results.ProcessMediaResult
import com.liskovsoft.smartyoutubetv2.sabr.parser.results.ProcessSabrSeekResult
import com.liskovsoft.smartyoutubetv2.sabr.parser.results.ProcessStreamProtectionStatusResult
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.FormatInitializationMetadata
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.LiveMetadata
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.MediaHeader
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.NextRequestPolicy
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.SabrContextSendingPolicy
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.SabrContextUpdate
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.SabrSeek
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.StreamProtectionStatus
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.StreamProtectionStatus.Status
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext.ClientInfo
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.StreamerContext.SabrContext
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.TimeRange
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

class SabrProcessor(
    @NonNull videoPlaybackUstreamerConfig: String,
    @NonNull clientInfo: ClientInfo,
    liveSegmentTargetDurationSec: Int,
    liveSegmentTargetDurationToleranceMs: Int,
    playerTimeMs: Long,
    @Nullable `poToken`: String?,
    postLive: Boolean,
    @Nullable videoId: String?,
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

    fun getPlayerTimeMs(): Long {
        return playerTimeMs
    }

    fun setPlayerTimeMs(playerTimeMs: Long) {
        this.playerTimeMs = playerTimeMs
    }

    private fun initializeFormatSelector() {
        if (formatSelector == null) {
            formatSelector = emptySelector
        }
    }

    fun processMediaHeader(mediaHeader: MediaHeader): ProcessMediaHeaderResult {
        if (mediaHeader.hasVideoId() && videoId != null && !Helpers.equals(mediaHeader.videoId, videoId)) {
            throw SabrStreamError(
                String.format("Received unexpected MediaHeader for video %s (expecting %s)", mediaHeader.videoId, videoId)
            )
        }

        if (!mediaHeader.hasFormatId()) {
            throw SabrStreamError(String.format("FormatId not found in MediaHeader (media_header=%s)", mediaHeader))
        }

        val initializedFormat = selectedFormats[mediaHeader.formatId.toString()]

        if (initializedFormat == null) {
            throw SabrStreamError(String.format("Initialized format not found for %s", mediaHeader.formatId))
        }

        if (mediaHeader.hasCompressionAlgorithm()) {
            // Unknown when this is used, but it is not supported currently
            throw SabrStreamError(String.format("Compression not supported in MediaHeader (media_header=%s)", mediaHeader))
        }

        val sequenceNumber = if (mediaHeader.hasSequenceNumber()) mediaHeader.sequenceNumber else NO_VALUE
        val isInitSegment = mediaHeader.isInitSeg

        if (sequenceNumber == NO_VALUE && !isInitSegment) {
            throw SabrStreamError(String.format("Sequence number not found in MediaHeader (media_header=%s)", mediaHeader))
        }

        initializedFormat.sequenceLmt = if (mediaHeader.hasSequenceLmt()) mediaHeader.sequenceLmt else NO_VALUE.toLong()

        val timeRange: TimeRange? = if (mediaHeader.hasTimeRange()) mediaHeader.timeRange else null
        val startMs = if (mediaHeader.hasStartMs()) {
            mediaHeader.startMs
        } else if (timeRange != null && timeRange.hasStartTicks() && timeRange.hasTimescale()) {
            Utils.ticksToMs(timeRange.startTicks, timeRange.timescale.toLong())
        } else {
            0
        }

        // Calculate duration of this segment
        // For videos, either duration_ms or time_range should be present
        // For live streams, calculate segment duration based on live metadata target segment duration
        val actualDurationMs = if (mediaHeader.hasDurationMs()) {
            mediaHeader.durationMs
        } else if (timeRange != null && timeRange.hasDurationTicks() && timeRange.hasTimescale()) {
            Utils.ticksToMs(timeRange.durationTicks, timeRange.timescale.toLong())
        } else {
            NO_VALUE.toLong()
        }

        var estimatedDurationMs = NO_VALUE
        if (isLive()) {
            // Underestimate the duration of the segment slightly as
            // the real duration may be slightly shorter than the target duration.
            estimatedDurationMs = (getLiveSegmentTargetDurationSec() * 1_000) - getLiveSegmentTargetDurationToleranceMs()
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
        val hasStart = mediaHeader.hasStartMs() ||
            timeRange != null && timeRange.hasStartTicks() && timeRange.hasTimescale()

        if (isLive() && !isInitSegment && hasStart) {
            newestLiveHeaders[mediaHeader.itag] = mediaHeader.toBuilder()
                .setStartMs(startMs)
                .setDurationMs(durationMs)
                .build()
        }

        var estimatedContentLength = NO_VALUE.toLong()
        if (isLive() && !mediaHeader.hasContentLength() && mediaHeader.hasBitrateBps()) {
            estimatedContentLength = Math.ceil(mediaHeader.bitrateBps * (durationMs.toDouble() / 1_000)).toLong()
        }

        val segment = Segment(
            mediaHeader,
            mediaHeader.formatId,
            isInitSegment,
            durationMs,
            if (mediaHeader.hasStartRange()) mediaHeader.startRange else NO_VALUE.toLong(),
            sequenceNumber,
            if (mediaHeader.hasContentLength()) mediaHeader.contentLength else estimatedContentLength,
            estimatedContentLength != NO_VALUE.toLong(),
            startMs,
            initializedFormat,
            actualDurationMs == 0L || actualDurationMs == NO_VALUE.toLong(),
            initializedFormat.discard,
            false,
            if (mediaHeader.hasSequenceLmt()) mediaHeader.sequenceLmt else NO_VALUE.toLong()
        )

        partialSegments[Utils.toLong(mediaHeader.headerId)] = segment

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

        Log.d(
            TAG, "Initialized Media Header %s for sequence %s. Segment: %s",
            Utils.toLong(mediaHeader.headerId), sequenceNumber, segment
        )

        return result
    }

    @Throws(IOException::class, InterruptedException::class)
    fun processMedia(headerId: Long, contentLength: Int, data: ExtractorInput): ProcessMediaResult {
        val segment = partialSegments[headerId]
        if (segment == null) {
            Log.e(TAG, "Header ID %s not found", headerId)
            throw SabrStreamError(String.format("Header ID %s not found in partial segments", headerId))
        }

        val segmentStartBytes = segment.receivedDataLength
        segment.receivedDataLength += contentLength

        val result = ProcessMediaResult()

        if (!segment.discard) {
            Log.d(TAG, "processMedia: part created. contentLength: %s", contentLength)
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
            Log.d(TAG, "processMedia: part discarded. contentLength: %s, itag: %s", contentLength, segment.formatId.itag)
            data.skipFully(contentLength)
        }

        return result
    }

    fun processMediaEnd(headerId: Long): ProcessMediaEndResult {
        val segment = partialSegments.remove(headerId)
        if (segment == null) {
            Log.e(TAG, "Header ID %s not found", headerId)
            throw SabrStreamError(String.format("Header ID %s not found in partial segments", headerId))
        }

        if (!segment.mediaHeader.isInitSeg) {
            var mediaHeader = segment.mediaHeader

            // A live segment's header has no duration: the estimate is kept (see processMediaHeader), or the next request asks for the
            // time this segment starts at (see getSegmentStartTimeMs)
            if (isLive() && !mediaHeader.hasDurationMs() && segment.durationMs > 0) {
                mediaHeader = mediaHeader.toBuilder().setDurationMs(segment.durationMs).build()
            }

            initializedFormats[mediaHeader.itag] = mediaHeader

            if (!responseFirstHeaders.containsKey(mediaHeader.itag)) {
                responseFirstHeaders[mediaHeader.itag] = mediaHeader
            }
        }

        Log.d(
            TAG, "MediaEnd for %s (sequence %s, data length = %s)",
            segment.formatId, segment.sequenceNumber, segment.receivedDataLength
        )

        val result = ProcessMediaEndResult()

        // Only count received segments as new segments if they are not consumed.
        // Discarded segments that are not consumed are considered new segments.
        if (!segment.consumed) {
            result.isNewSegment = true
        }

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
            Log.d(TAG, "Discarding media for %s", segment.initializedFormat.formatId)
        }

        if (segment.isInitSegment) {
            segment.initializedFormat.initSegment = segment
            // Do not create a consumed range for init segments
            return result
        }

        if (segment.initializedFormat.currentSegment != null && isLive()) {
            val previousSegment = segment.initializedFormat.currentSegment!!
            Log.d(
                TAG, "Previous segment %s for format %s " +
                        "estimated duration difference from this segment (%s): %sms",
                previousSegment.sequenceNumber, segment.formatId, segment.sequenceNumber,
                segment.startMs - (previousSegment.startMs + previousSegment.durationMs)
            )
        }

        segment.initializedFormat.currentSegment = segment

        if (segment.consumed) {
            // Segment is already consumed, do not create a new consumed range. It was probably discarded.
            // This can be expected to happen in the case of video-only, where we discard the audio track (and mark it as entirely buffered)
            // We still want to create/update consumed range for discarded media IF it is not already consumed
            Log.d(
                TAG, "%s} segment %s already consumed, not creating or updating consumed range (discard=%s)",
                segment.formatId, segment.sequenceNumber, segment.discard
            )
            return result
        }

        // Try to find a consumed range for this segment in sequence
        val consumedRange: ConsumedRange? = Helpers.findFirst(
            segment.initializedFormat.consumedRanges
        ) { cr -> cr.endSequenceNumber == segment.sequenceNumber - 1 }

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
            Log.d(
                TAG, "Created new consumed range for %s %s",
                segment.initializedFormat.formatId,
                segment.initializedFormat.consumedRanges[segment.initializedFormat.consumedRanges.size - 1]
            )
            return result
        }

        // Update the existing consumed range to include this segment
        consumedRange.endSequenceNumber = segment.sequenceNumber
        consumedRange.durationMs = (segment.startMs - consumedRange.startTimeMs) + segment.durationMs

        // TODO: Conduct a seek on consumed ranges

        return result
    }

    fun processStreamProtectionStatus(streamProtectionStatus: StreamProtectionStatus): ProcessStreamProtectionStatusResult {
        this.streamProtectionStatus = if (streamProtectionStatus.hasStatus()) streamProtectionStatus.status else null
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
            Log.w(TAG, "Received an unknown StreamProtectionStatus: %s", streamProtectionStatus)
        }

        val result = ProcessStreamProtectionStatusResult()

        if (resultStatus != null) {
            result.sabrPart = PoTokenStatusSabrPart(resultStatus)
        }

        return result
    }

    fun processFormatInitializationMetadata(formatInitMetadata: FormatInitializationMetadata): ProcessFormatInitializationMetadataResult {
        val result = ProcessFormatInitializationMetadataResult()

        if (formatInitMetadata.hasFormatId() && selectedFormats.containsKey(formatInitMetadata.formatId.toString())) {
            Log.d(TAG, "Format %s already initialized", formatInitMetadata.formatId)
            return result
        }

        if (formatInitMetadata.hasVideoId() && videoId != null && formatInitMetadata.videoId != videoId) {
            throw SabrStreamError(
                String.format(
                    "Received unexpected Format Initialization Metadata for video" +
                            "  %s (expecting %s)", formatInitMetadata.videoId, videoId
                )
            )
        }

        val formatSelector = matchFormatSelector(formatInitMetadata)

        if (formatSelector == null) {
            // Should not happen. If we ignored the format the server may refuse to send us any more data
            throw SabrStreamError(
                String.format("Received format %s but it does not match any format selector", formatInitMetadata.formatId)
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
            if (formatInitMetadata.hasDurationUnits()) formatInitMetadata.durationUnits else -1,
            if (formatInitMetadata.hasDurationTimescale()) formatInitMetadata.durationTimescale else -1
        )

        var totalSegments = if (formatInitMetadata.hasEndSegmentNumber()) formatInitMetadata.endSegmentNumber else -1
        val liveMetadata = this.liveMetadata

        if (totalSegments == -1L && liveMetadata != null && liveMetadata.hasHeadSequenceNumber()) {
            totalSegments = liveMetadata.headSequenceNumber.toLong()
        }

        val initializedFormat = SelectedFormat(
            if (formatInitMetadata.hasFormatId()) formatInitMetadata.formatId else null,
            durationMs,
            if (formatInitMetadata.hasEndTimeMs()) formatInitMetadata.endTimeMs else -1,
            if (formatInitMetadata.hasMimeType()) formatInitMetadata.mimeType else null,
            if (formatInitMetadata.hasVideoId()) formatInitMetadata.videoId else null,
            formatSelector,
            totalSegments,
            formatSelector.isDiscardMedia()
        )

        totalDurationMs = Math.max(
            if (totalDurationMs != -1L) totalDurationMs else 0,
            Math.max(
                if (formatInitMetadata.hasEndTimeMs()) formatInitMetadata.endTimeMs else 0,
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

        if (formatInitMetadata.hasFormatId()) {
            selectedFormats[formatInitMetadata.formatId.toString()] = initializedFormat
            Log.d(TAG, "Initialized Format: %s", initializedFormat.formatId)
        }

        if (!initializedFormat.discard) {
            result.sabrPart = FormatInitializedSabrPart(
                formatInitMetadata.formatId,
                formatSelector,
                if (formatInitMetadata.hasEndTimeMs()) formatInitMetadata.endTimeMs else -1
            )
        }

        return result
    }

    fun processNextRequestPolicy(nextRequestPolicy: NextRequestPolicy) {
        this.nextRequestPolicy = nextRequestPolicy
        Log.d(TAG, "Registered new NextRequestPolicy: %s", nextRequestPolicy)
    }

    fun processLiveMetadata(liveMetadata: LiveMetadata): ProcessLiveMetadataResult {
        this.liveMetadata = liveMetadata

        if (liveMetadata.hasHeadSequenceTimeMs()) {
            totalDurationMs = liveMetadata.headSequenceTimeMs
        }

        // If we have a head sequence number, we need to update the total sequences for each initialized format
        // For livestreams, it is not available in the format initialization metadata
        if (liveMetadata.hasHeadSequenceNumber()) {
            for (izf in selectedFormats.values) {
                izf.totalSegments = liveMetadata.headSequenceNumber.toLong()
            }
        }

        val result = ProcessLiveMetadataResult()

        // If the current player time is less than the min dvr time, simulate a server seek to the min dvr time.
        // The server SHOULD send us a SABR_SEEK part in this case, but it does not always happen (e.g. ANDROID_VR)
        // The server SHOULD NOT send us segments before the min dvr time, so we should assume that the player time is correct.
        val minSeekableTimeMs = Utils.ticksToMs(
            if (liveMetadata.hasMinSeekableTimeTicks()) liveMetadata.minSeekableTimeTicks else -1,
            if (liveMetadata.hasMinSeekableTimescale()) liveMetadata.minSeekableTimescale.toLong() else -1
        )
        if (minSeekableTimeMs != -1L && playerTimeMs > 0 && playerTimeMs < minSeekableTimeMs) {
            Log.d(
                TAG, "Player time %s is less than min seekable time %s, simulating server seek",
                playerTimeMs, minSeekableTimeMs
            )
            playerTimeMs = minSeekableTimeMs
            for (izf in selectedFormats.values) {
                izf.currentSegment = null // Clear the current segment as we expect segments to no longer be in order.
                result.seekSabrParts.add(
                    MediaSeekSabrPart(
                        MediaSeekSabrPart.Reason.SERVER_SEEK,
                        izf.formatId!!,
                        izf.formatSelector
                    )
                )
            }
        }

        return result
    }

    fun processSabrSeek(sabrSeek: SabrSeek): ProcessSabrSeekResult {
        val seekTo = Utils.ticksToMs(
            if (sabrSeek.hasSeekMediaTime()) sabrSeek.seekMediaTime else -1,
            if (sabrSeek.hasSeekMediaTimescale()) sabrSeek.seekMediaTimescale.toLong() else -1
        )
        if (seekTo == -1L) {
            throw SabrStreamError(String.format("Server sent a SabrSeek part that is missing required seek data: %s", sabrSeek))
        }
        Log.d(TAG, "Seeking to %sms", seekTo)
        playerTimeMs = seekTo

        val result = ProcessSabrSeekResult()

        // Clear latest segment of each initialized format
        // as we expect them to no longer be in order.
        for (initializedFormat in selectedFormats.values) {
            initializedFormat.currentSegment = null
            result.seekSabrParts.add(
                MediaSeekSabrPart(
                    MediaSeekSabrPart.Reason.SERVER_SEEK,
                    initializedFormat.formatId!!,
                    initializedFormat.formatSelector
                )
            )
        }
        return result
    }

    fun processSabrContextUpdate(sabrCtxUpdate: SabrContextUpdate) {
        if (!sabrCtxUpdate.hasType() || !sabrCtxUpdate.hasValue() || !sabrCtxUpdate.hasWritePolicy()) {
            Log.w(TAG, "Received an invalid SabrContextUpdate, ignoring")
            return
        }

        if (sabrCtxUpdate.writePolicy == SabrContextUpdate.SabrContextWritePolicy.SABR_CONTEXT_WRITE_POLICY_KEEP_EXISTING &&
            sabrContextUpdates.containsKey(sabrCtxUpdate.type)
        ) {
            Log.d(
                TAG, "Received a SABR Context Update with write_policy=KEEP_EXISTING" +
                        " matching an existing SABR Context Update. Ignoring update"
            )
            return
        }

        Log.w(
            TAG, "Received a SABR Context Update. YouTube is likely trying to force ads on the client. " +
                    "This may cause issues with playback."
        )

        sabrContextUpdates[sabrCtxUpdate.type] = sabrCtxUpdate
        if (sabrCtxUpdate.hasSendByDefault()) {
            sabrContextsToSend.add(sabrCtxUpdate.type)
        }
        Log.d(TAG, "Registered SabrContextUpdate %s", sabrCtxUpdate)
    }

    fun processSabrContextSendingPolicy(sabrCtxSendingPolicy: SabrContextSendingPolicy) {
        for (startType in sabrCtxSendingPolicy.startPolicyList) {
            if (!sabrContextsToSend.contains(startType)) {
                Log.d(TAG, "Server requested to enable SABR Context Update for type %s", startType)
                sabrContextsToSend.add(startType)
            }
        }

        for (stopType in sabrCtxSendingPolicy.stopPolicyList) {
            if (!sabrContextsToSend.contains(stopType)) {
                Log.d(TAG, "Server requested to disable SABR Context Update for type %s", stopType)
                sabrContextsToSend.remove(stopType)
            }
        }

        for (discardType in sabrCtxSendingPolicy.discardPolicyList) {
            if (!sabrContextsToSend.contains(discardType)) {
                Log.d(TAG, "Server requested to discard SABR Context Update for type %s", discardType)
                sabrContextUpdates.remove(discardType)
            }
        }
    }

    fun isLive(): Boolean {
        return liveMetadata != null || live
    }

    fun getLiveHeadSequenceNumber(): Long {
        val metadata = liveMetadata
        return if (metadata != null && metadata.hasHeadSequenceNumber()) metadata.headSequenceNumber.toLong() else -1
    }

    fun setLive(live: Boolean) {
        this.live = live
    }

    /**
     * Of the streams fetched again (see SabrManifest#refreshSession, #requestSessionRefresh): the requests from now on send it
     */
    fun setPoToken(@Nullable `poToken`: String?) {
        attestation = poToken
    }

    fun getLiveSegmentTargetDurationToleranceMs(): Int {
        return liveSegmentTargetDurationToleranceMs
    }

    fun getLiveSegmentTargetDurationSec(): Int {
        return liveSegmentTargetDurationSec
    }

    fun getSegmentStartTimeMs(iTag: Int): Long {
        val mediaHeader = initializedFormats[iTag]

        if (mediaHeader == null || mediaHeader.startMs == -1L) {
            return 0
        }

        return mediaHeader.startMs + mediaHeader.durationMs
    }

    /**
     * False until a media segment is received for the format (or after [reset]).
     */
    fun hasSegmentStartTime(iTag: Int): Boolean {
        val mediaHeader = initializedFormats[iTag]

        return mediaHeader != null && mediaHeader.startMs != -1L
    }

    fun getSegmentDurationMs(iTag: Int): Long {
        val mediaHeader = initializedFormats[iTag]

        if (mediaHeader == null) {
            return 0
        }

        return mediaHeader.durationMs
    }

    fun getBackoffTimeMs(): Int {
        return nextRequestPolicy?.backoffTimeMs ?: 0
    }

    fun createStreamerContext(): StreamerContext {
        val builder = StreamerContext.newBuilder()
            .setPlaybackCookie(nextRequestPolicy?.playbackCookie?.toByteString() ?: ByteString.EMPTY)
            .setClientInfo(clientInfo)
            .addAllSabrContexts(createSabrContexts())
            .addAllUnsentSabrContexts(createUnsentSabrContexts())

        val attestation = this.attestation
        if (!attestation.isNullOrEmpty()) {
            builder.setPoToken(ByteString.copyFrom(Base64.decode(attestation, Base64.URL_SAFE)))
        }

        return builder.build()
    }

    private fun createSabrContexts(): MutableList<SabrContext> {
        val result = ArrayList<SabrContext>()

        for (context in sabrContextUpdates.values) {
            if (sabrContextsToSend.contains(context.type)) {
                result.add(
                    SabrContext.newBuilder()
                        .setType(context.type)
                        .setValue(context.value)
                        .build()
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

        if (formatSelector.match(formatInitMetadata.formatId, formatInitMetadata.mimeType)) {
            return formatSelector
        }

        // Some SABR responses contain initialization data for the other enabled
        // track even when this chunk source requested only audio or only video.
        // Keep the server informed that the format was consumed, but do not pass
        // cross-track media to this source's extractor.
        return emptySelector
    }

    @NonNull
    fun getFormatSelector(): FormatSelector {
        return formatSelector!!
    }

    fun setFormatSelector(formatSelector: FormatSelector) {
        this.formatSelector = formatSelector
        initializeFormatSelector()
    }

    @NonNull
    fun getInitializedFormats(): MutableMap<Int, MediaHeader> {
        return initializedFormats
    }

    /**
     * Of a live stream, the newest media segment's header read for the format since the last reset, its media maybe still to come;
     * null for none
     */
    @Nullable
    fun getNewestLiveHeader(iTag: Int): MediaHeader? {
        return newestLiveHeaders[iTag]
    }

    /**
     * Of the response being read (or the last one read), the first media segment's header of the format that ended in it; null for none
     */
    @Nullable
    fun getResponseFirstHeader(iTag: Int): MediaHeader? {
        return responseFirstHeaders[iTag]
    }

    fun onResponseStart() {
        responseFirstHeaders.clear()
    }

    fun reset(iTag: Int) {
        newestLiveHeaders.remove(iTag)
        responseFirstHeaders.remove(iTag)
        val mediaHeader = initializedFormats[iTag]

        if (mediaHeader != null) {
            val newHeader = mediaHeader.toBuilder()
                .setStartMs(-1)
                .setSequenceNumber(0)
                .build()
            initializedFormats[iTag] = newHeader
        }
    }

    companion object {
        private val TAG = SabrProcessor::class.java.simpleName
        private const val NO_VALUE = -1
    }
}
