package com.liskovsoft.smartyoutubetv2.sabr

import android.annotation.SuppressLint
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.CheckResult
import androidx.annotation.Nullable
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Assertions
import androidx.media3.common.util.Log
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.LoadingInfo
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.BehindLiveWindowException
import androidx.media3.exoplayer.source.chunk.BaseMediaChunkOutput
import androidx.media3.exoplayer.source.chunk.Chunk
import androidx.media3.exoplayer.source.chunk.ChunkExtractor
import androidx.media3.exoplayer.source.chunk.ChunkHolder
import androidx.media3.exoplayer.source.chunk.ContainerMediaChunk
import androidx.media3.exoplayer.source.chunk.InitializationChunk
import androidx.media3.exoplayer.source.chunk.MediaChunk
import androidx.media3.exoplayer.source.chunk.MediaChunkIterator
import androidx.media3.exoplayer.source.chunk.SingleSampleMediaChunk
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
import androidx.media3.exoplayer.upstream.LoaderErrorThrower
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import com.liskovsoft.smartyoutubetv2.sabr.PlayerEmsgHandler.PlayerTrackEmsgHandler
import com.liskovsoft.smartyoutubetv2.sabr.chunk.ChunkExtractorWrapper
import com.liskovsoft.smartyoutubetv2.sabr.chunk.RawCcExtractor
import com.liskovsoft.smartyoutubetv2.sabr.manifest.AdaptationSet
import com.liskovsoft.smartyoutubetv2.sabr.manifest.RangedUri
import com.liskovsoft.smartyoutubetv2.sabr.manifest.Representation
import com.liskovsoft.smartyoutubetv2.sabr.manifest.SabrManifest
import com.liskovsoft.smartyoutubetv2.sabr.parser.SabrStream
import com.liskovsoft.smartyoutubetv2.sabr.parser.adapter.SabrFragmentedMp4Adapter
import com.liskovsoft.smartyoutubetv2.sabr.parser.adapter.SabrMatroskaAdapter
import com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions.BrokenResponseError
import com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions.PoTokenError
import com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions.SabrBackoffError
import com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions.SabrProtocolError
import com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions.SabrReloadPlayerError
import com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions.SabrStreamError
import com.liskovsoft.smartyoutubetv2.sabr.parser.models.AudioSelector
import com.liskovsoft.smartyoutubetv2.sabr.parser.models.CaptionSelector
import com.liskovsoft.smartyoutubetv2.sabr.parser.models.FormatSelector
import com.liskovsoft.smartyoutubetv2.sabr.parser.models.VideoSelector
import com.liskovsoft.smartyoutubetv2.sabr.protos.misc.FormatId
import com.liskovsoft.smartyoutubetv2.sabr.protos.videostreaming.MediaHeader
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.util.ArrayList
import java.util.HashMap
import java.util.Map

open class DefaultSabrChunkSource(
    private val manifestLoaderErrorThrower: LoaderErrorThrower,
    manifest: SabrManifest,
    periodIndex: Int,
    private val adaptationSetIndices: IntArray,
    trackSelection: ExoTrackSelection,
    private val trackType: Int,
    private val dataSource: DataSource,
    private val elapsedRealtimeOffsetMs: Long,
    private val maxSegmentsPerLoad: Int,
    enableEventMessageTrack: Boolean,
    closedCaptionFormats: List<Format>,
    @Nullable private val playerTrackEmsgHandler: PlayerTrackEmsgHandler?
) : SabrChunkSource {
    class Factory(
        private val dataSourceFactory: DataSource.Factory,
        private val maxSegmentsPerLoad: Int
    ) : SabrChunkSource.Factory {

        constructor(dataSourceFactory: DataSource.Factory) : this(dataSourceFactory, 1)

        override fun createSabrChunkSource(
            manifestLoaderErrorThrower: LoaderErrorThrower,
            manifest: SabrManifest,
            periodIndex: Int,
            adaptationSetIndices: IntArray,
            trackSelection: ExoTrackSelection,
            type: Int,
            elapsedRealtimeOffsetMs: Long,
            enableEventMessageTrack: Boolean,
            closedCaptionFormats: List<Format>,
            playerEmsgHandler: PlayerTrackEmsgHandler?,
            transferListener: TransferListener?
        ): SabrChunkSource {
            val dataSource = dataSourceFactory.createDataSource()
            if (transferListener != null) {
                dataSource.addTransferListener(transferListener)
            }
            val source = DefaultSabrChunkSource(
                manifestLoaderErrorThrower,
                manifest,
                periodIndex,
                adaptationSetIndices,
                trackSelection,
                type,
                dataSource,
                elapsedRealtimeOffsetMs,
                maxSegmentsPerLoad,
                enableEventMessageTrack,
                closedCaptionFormats,
                playerEmsgHandler
            )
            source.enableLivePrefetch(dataSourceFactory, transferListener)
            return source
        }

    }

    private var manifest: SabrManifest
    private var periodIndex: Int
    private var trackSelection: ExoTrackSelection
    private var formatSelector: FormatSelector
    private var fatalError: IOException? = null
    private var missingLastSegment = false
    private var liveEdgeTimeUs: Long

    private val sabrStream: SabrStream?
    /**
     * By format, the media header whose segment start was last recorded (see recordSegmentStart)
     */
    private val recordedSegmentHeaders: MutableMap<Int, MediaHeader> = HashMap()
    @Nullable private val sampleDeduplicator: SabrSampleDeduplicator?
    private val sabrHeaders: MutableMap<String, String>
    private var nexChunkIdx = -1
    private var pendingSeekTimeUs = C.TIME_UNSET
    /**
     * Of a live stream: the next media chunk's request isn't sent before (elapsed realtime), see maybeWaitForLiveSegment
     */
    private var nextLiveLoadTimeMs = C.TIME_UNSET
    /**
     * The next init chunk's request isn't sent before (elapsed realtime), see maybeWaitForInit
     */
    private var nextInitLoadTimeMs = C.TIME_UNSET
    /**
     * The stream's NextRequestPolicy count when the last init chunk's request was made (see SabrStream#getNextRequestPolicyCount)
     */
    private var initRequestPolicyCount = 0
    /**
     * Of the last media chunk's request: its format's itag and the sequence number of the segment received last before it
     */
    private var liveRequestItag = -1
    private var liveRequestSequenceNumber = -1L
    /**
     * Of a live stream with short segments (see SabrLivePrefetcher), null otherwise
     */
    @Nullable private var livePrefetcher: SabrLivePrefetcher? = null
    /**
     * How many segments of the format the last response held (see maybePrefetch): 1 till one says, and after a seek
     */
    private var liveSegmentsPerResponse = 1
    /**
     * The newest segment's number when the last chunk was made, -1 for none since a seek
     */
    private var livePrefetchSequenceNumber = -1L
    /**
     * Of the session the last chunk's request was made with (see SabrManifest#getSessionId): a track loads one chunk at a time, so
     * a failed load is that chunk's
     */
    private var chunkSessionId = 0

    @JvmField
    protected val representationHolders: Array<RepresentationHolder>

    /**
     * @param manifestLoaderErrorThrower Throws errors affecting loading of manifests.
     * @param manifest The initial manifest.
     * @param periodIndex The index of the period in the manifest.
     * @param adaptationSetIndices The indices of the adaptation sets in the period.
     * @param trackSelection The track selection.
     * @param trackType The type of the tracks in the selection.
     * @param dataSource A {@link DataSource} suitable for loading the media data.
     * @param elapsedRealtimeOffsetMs If known, an estimate of the instantaneous difference between
     *     server-side unix time and {@link SystemClock#elapsedRealtime()} in milliseconds, specified
     *     as the server's unix time minus the local elapsed time. If unknown, set to 0.
     * @param maxSegmentsPerLoad The maximum number of segments to combine into a single request. Note
     *     that segments will only be combined if their {@link Uri}s are the same and if their data
     *     ranges are adjacent.
     * @param enableEventMessageTrack Whether to output an event message track.
     * @param closedCaptionFormats The {@link Format Formats} of closed caption tracks to be output.
     * @param playerTrackEmsgHandler The {@link PlayerTrackEmsgHandler} instance to handle emsg
     *     messages targeting the player. Maybe null if this is not necessary.
     */
    init {
        this.manifest = manifest
        this.periodIndex = periodIndex
        this.trackSelection = trackSelection
        this.formatSelector = createFormatSelector(trackType, trackSelection)

        val periodDurationUs = manifest.getPeriodDurationUs(periodIndex)
        liveEdgeTimeUs = C.TIME_UNSET

        sabrHeaders = HashMap()
        sabrHeaders["Content-Type"] = "application/x-protobuf"
        //sabrHeaders.put("Accept-Encoding", "identity");
        sabrHeaders["Accept"] = "application/vnd.yt-ump"

        val representations = getRepresentations()
        var stream: SabrStream? = null
        val holders = ArrayList<RepresentationHolder>(trackSelection.length())
        for (i in 0 until trackSelection.length()) {
            val representation = representations[trackSelection.getIndexInTrackGroup(i)]
            if (stream == null && RepresentationHolder.needsExtractor(representation)) {
                stream = manifest.getSabrStream(trackType)
                stream.setFormatSelector(formatSelector)
            }
            holders.add(
                RepresentationHolder(
                    periodDurationUs,
                    trackType,
                    representation,
                    enableEventMessageTrack,
                    closedCaptionFormats,
                    playerTrackEmsgHandler,
                    stream
                )
            )
        }
        representationHolders = holders.toTypedArray()
        this.sabrStream = stream
        this.sampleDeduplicator = if (stream != null) SabrSampleDeduplicator(stream) else null

        // A request of the stream that had no answer is sent again on the stream's next host (see moveToNextHost)
        if (stream != null && dataSource is SabrNextHost.Receiver) {
            (dataSource as SabrNextHost.Receiver).setNextHost(object : SabrNextHost {
                override fun moveToNextHost(unansweredUrl: String): String? {
                    return this@DefaultSabrChunkSource.moveToNextHost(unansweredUrl)
                }
            })
        }

        // Requests that crawl on host after host ask for a new session, swapped in while the player plays what it buffered (see
        // SabrManifest#requestSessionRenewal). Not a live stream's: its server may hold a request at its head, which isn't a crawl.
        if (stream != null && !manifest.isLive() && dataSource is SabrSessionRenewal.Receiver) {
            (dataSource as SabrSessionRenewal.Receiver).setSessionRenewal(object : SabrSessionRenewal {
                override fun getSessionId(): Int {
                    return this@DefaultSabrChunkSource.manifest.getSessionId()
                }

                override fun getRequestSessionId(): Int {
                    return chunkSessionId
                }

                override fun renewSession(requestSessionId: Int): Boolean {
                    return this@DefaultSabrChunkSource.manifest.requestSessionRenewal(requestSessionId)
                }
            })
        }
    }

    /**
     * Of a live stream with segments of up to 2 s: the next ones are asked for while the player loads one (see SabrLivePrefetcher)
     */
    /* package */ internal open fun enableLivePrefetch(dataSourceFactory: DataSource.Factory, @Nullable transferListener: TransferListener?) {
        if (sabrStream != null && manifest.isLive() && manifest.liveSegmentTargetDurationSec <= SabrLivePrefetcher.MAX_SEGMENT_DURATION_SEC) {
            livePrefetcher = SabrLivePrefetcher(dataSourceFactory, transferListener)
        }
    }

    override fun updateManifest(newManifest: SabrManifest, newPeriodIndex: Int) {
        try {
            manifest = newManifest
            periodIndex = newPeriodIndex
            val periodDurationUs = manifest.getPeriodDurationUs(periodIndex)
            val representations = getRepresentations()
            for (i in representationHolders.indices) {
                val representation = representations[trackSelection.getIndexInTrackGroup(i)]
                representationHolders[i] =
                    representationHolders[i].copyWithNewRepresentation(periodDurationUs, representation)
            }
        } catch (e: BehindLiveWindowException) {
            fatalError = e
        }
    }

    override fun updateTrackSelection(trackSelection: ExoTrackSelection) {
        this.trackSelection = trackSelection
        this.formatSelector = createFormatSelector(trackType, trackSelection)
    }

    override fun getAdjustedSeekPositionUs(positionUs: Long, seekParameters: SeekParameters): Long {
        // Segments are aligned across representations, so any segment index will do.
        //for (RepresentationHolder representationHolder : representationHolders) {
        //    if (representationHolder.segmentIndex != null) {
        //        long segmentNum = representationHolder.getSegmentNum(positionUs);
        //        long firstSyncUs = representationHolder.getSegmentStartTimeUs(segmentNum);
        //        long secondSyncUs =
        //                firstSyncUs < positionUs && segmentNum < representationHolder.getSegmentCount() - 1
        //                        ? representationHolder.getSegmentStartTimeUs(segmentNum + 1)
        //                        : firstSyncUs;
        //        return Util.resolveSeekPositionUs(positionUs, seekParameters, firstSyncUs, secondSyncUs);
        //    }
        //}

        // Clamp a seek target that lands at/past the end of the video. Without this, seeking to
        // exactly periodDurationUs (e.g. the app's "pause on end" logic parking the player at
        // getDurationMs()) leaves nothing left to buffer, so getNextChunk() immediately re-signals
        // endOfStream, which re-triggers STATE_ENDED, which re-triggers that same seek-to-end logic
        // again - an infinite onTracksChanged()/STATE_ENDED loop every time playback reaches the end.
        for (representationHolder in representationHolders) {
            val periodDurationUs = representationHolder.periodDurationUs
            if (periodDurationUs != C.TIME_UNSET && positionUs >= periodDurationUs) {
                // The constant is usually smaller than the real value in sabrStream.getEndOfStreamSeekToleranceMs()
                return Math.max(0L, periodDurationUs - END_OF_STREAM_SEEK_TOLERANCE_US)
            }
        }
        // We don't have a segment index to adjust the seek position with yet.
        return positionUs
    }

    @Throws(IOException::class)
    override fun maybeThrowError() {
        val error = fatalError
        if (error != null) {
            throw error
        } else {
            manifestLoaderErrorThrower.maybeThrowError()
        }
    }

    override fun getPreferredQueueSize(playbackPositionUs: Long, queue: List<MediaChunk>): Int {
        if (fatalError != null || trackSelection.length() < 2) {
            return queue.size
        }
        val preferredQueueSize = trackSelection.evaluateQueueSize(playbackPositionUs, queue)
        if (preferredQueueSize < queue.size && sampleDeduplicator != null) {
            sampleDeduplicator.reset() // the queued chunks past the preferred size may be discarded
        }
        return preferredQueueSize
    }

    override fun shouldCancelLoad(positionUs: Long, chunk: Chunk, queue: List<MediaChunk>): Boolean {
        return false
    }

    override fun release() {
        for (representationHolder in representationHolders) {
            representationHolder.extractorWrapper?.release()
        }
    }
    override fun getNextChunk(loadingInfo: LoadingInfo, loadPositionUs: Long, queue: List<MediaChunk>, out: ChunkHolder) {
        val playbackPositionUs = loadingInfo.playbackPositionUs
        if (fatalError != null) {
            return
        }

        // The server asked for the player response again: the requests wait for the new session (see SabrManifest#requestSessionRefresh)
        val stream = sabrStream
        if (stream != null && manifest.isSessionRefreshPending()) {
            out.chunk = SessionWaitChunk(dataSource, trackSelection.getSelectedFormat(), trackSelection.getSelectionReason(),
                trackSelection.getSelectionData(), manifest)
            return
        }

        val bufferedDurationUs = loadPositionUs - playbackPositionUs
        val timeToLiveEdgeUs = resolveTimeToLiveEdgeUs(playbackPositionUs)
        val presentationPositionUs =
            C.msToUs(manifest.availabilityStartTimeMs) +
                    C.msToUs(manifest.getPeriod(periodIndex).startMs) +
                    loadPositionUs

        if (playerTrackEmsgHandler != null
            && playerTrackEmsgHandler.maybeRefreshManifestBeforeLoadingNextChunk(
                presentationPositionUs
            )
        ) {
            return
        }

        val nowUnixTimeUs = getNowUnixTimeUs()
        val previous = if (queue.isEmpty()) null else queue[queue.size - 1]
        val chunkIterators = Array(trackSelection.length()) { MediaChunkIterator.EMPTY }
        //for (int i = 0; i < chunkIterators.length; i++) {
        //    RepresentationHolder representationHolder = representationHolders[i];
        //    if (representationHolder.segmentIndex == null) {
        //        chunkIterators[i] = MediaChunkIterator.EMPTY;
        //    } else {
        //        long firstAvailableSegmentNum =
        //                representationHolder.getFirstAvailableSegmentNum(manifest, periodIndex, nowUnixTimeUs);
        //        long lastAvailableSegmentNum =
        //                representationHolder.getLastAvailableSegmentNum(manifest, periodIndex, nowUnixTimeUs);
        //        long segmentNum =
        //                getSegmentNum(
        //                        representationHolder,
        //                        previous,
        //                        loadPositionUs,
        //                        firstAvailableSegmentNum,
        //                        lastAvailableSegmentNum);
        //        if (segmentNum < firstAvailableSegmentNum) {
        //            chunkIterators[i] = MediaChunkIterator.EMPTY;
        //        } else {
        //            chunkIterators[i] =
        //                    new RepresentationSegmentIterator(
        //                            representationHolder, segmentNum, lastAvailableSegmentNum);
        //        }
        //    }
        //}

        trackSelection.updateSelectedTrack(
            playbackPositionUs, bufferedDurationUs, timeToLiveEdgeUs, queue, chunkIterators
        )

        val representationHolder =
            representationHolders[trackSelection.getSelectedIndex()]

        // External captions contain the entire subtitle track in one sample.
        val extractorWrapper = representationHolder.extractorWrapper
        if (extractorWrapper == null && previous != null) {
            out.endOfStream = true
            return
        }

        if (extractorWrapper != null) {
            val selectedRepresentation = representationHolder.representation
            var pendingInitializationUri: RangedUri? = null
            var pendingIndexUri: RangedUri? = null
            if (extractorWrapper.getSampleFormats() == null) {
                pendingInitializationUri = selectedRepresentation.getInitializationUri()
            }
            // No segment index in SABR
            //if (representationHolder.segmentIndex == null) {
            //    pendingIndexUri = selectedRepresentation.getIndexUri();
            //}
            //if (pendingInitializationUri != null || pendingIndexUri != null) {
            if (pendingInitializationUri != null) {
                // We have initialization and/or index requests to make.
                out.chunk = newInitializationChunk(
                    representationHolder, dataSource,
                    trackSelection.getSelectedFormat(), trackSelection.getSelectionReason(),
                    trackSelection.getSelectionData(), pendingInitializationUri, pendingIndexUri
                )
                return
            }
        }

        val periodDurationUs = representationHolder.periodDurationUs
        val periodEnded = periodDurationUs != C.TIME_UNSET

        // FIX: fire ending event on a video end
        // Tolerance needed: on some (usually short/sponsor at end) videos, real segment duration falls a fraction
        // of a second short of periodDurationUs, so a strict ">=" never fires and getNextChunk() loops forever
        if (periodEnded && (loadPositionUs + NEAR_END_TOLERANCE_US) >= periodDurationUs) {
            // No segment index in SABR, so we can't compare per-segment boundaries like stock
            // DASH does — comparing loadPositionUs directly against periodDurationUs is the
            // SABR equivalent. Without this, getNextChunk() keeps firing "next chunk" requests
            // past the real end of the video forever, and the player never reaches STATE_ENDED.
            out.endOfStream = true
            return
        }

        //if (representationHolder.getSegmentCount() == 0) {
        //    // The index doesn't define any segments.
        //    out.endOfStream = periodEnded;
        //    return;
        //}

        //long firstAvailableSegmentNum =
        //        representationHolder.getFirstAvailableSegmentNum(manifest, periodIndex, nowUnixTimeUs);
        //long lastAvailableSegmentNum =
        //        representationHolder.getLastAvailableSegmentNum(manifest, periodIndex, nowUnixTimeUs);

        //updateLiveEdgeTimeUs(representationHolder, lastAvailableSegmentNum);

        //long segmentNum =
        //        getSegmentNum(
        //                representationHolder,
        //                previous,
        //                loadPositionUs,
        //                firstAvailableSegmentNum,
        //                lastAvailableSegmentNum);
        //if (segmentNum < firstAvailableSegmentNum) {
        //    // This is before the first chunk in the current manifest.
        //    fatalError = new BehindLiveWindowException();
        //    return;
        //}
        //
        //if (segmentNum > lastAvailableSegmentNum
        //        || (missingLastSegment && segmentNum >= lastAvailableSegmentNum)) {
        //    // The segment is beyond the end of the period.
        //    out.endOfStream = periodEnded;
        //    return;
        //}

        //if (periodEnded && representationHolder.getSegmentStartTimeUs(segmentNum) >= periodDurationUs) {
        //    // The period duration clips the period to a position before the segment.
        //    out.endOfStream = true;
        //    return;
        //}

        //int maxSegmentCount =
        //        (int) Math.min(maxSegmentsPerLoad, lastAvailableSegmentNum - segmentNum + 1);
        //if (periodDurationUs != C.TIME_UNSET) {
        //    while (maxSegmentCount > 1
        //            && representationHolder.getSegmentStartTimeUs(segmentNum + maxSegmentCount - 1)
        //            >= periodDurationUs) {
        //        // The period duration clips the period to a position before the last segment in the range
        //        // [segmentNum, segmentNum + maxSegmentCount - 1]. Reduce maxSegmentCount.
        //        maxSegmentCount--;
        //    }
        //}

        var seekTimeUs = if (queue.isEmpty()) loadPositionUs else C.TIME_UNSET
        if (queue.isEmpty()) {
            nextLiveLoadTimeMs = C.TIME_UNSET // a seek asks for another time, at once
        }
        if (queue.isEmpty() && sampleDeduplicator != null) {
            sampleDeduplicator.reset() // nothing is queued
        }
        if (stream != null) {
            if (seekTimeUs != C.TIME_UNSET) {
                pendingSeekTimeUs = seekTimeUs
            } else if (pendingSeekTimeUs != C.TIME_UNSET) {
                val formatId = formatSelector.getSelectedFormatId()
                if (stream.hasSegmentStartTime(if (formatId != null) formatId.itag else -1)) {
                    pendingSeekTimeUs = C.TIME_UNSET // the seek landed
                } else {
                    // FIX: the seek chunk failed (e.g. retried on an alternate media network) before
                    // any segment arrived. The stream time is reset to 0 at this point, so without the
                    // seek target the server would send segments from the start of the video.
                    Log.w(TAG, "Retrying the seek to " + C.usToMs(pendingSeekTimeUs) + "ms")
                    seekTimeUs = pendingSeekTimeUs
                }
            }
        }
        out.chunk =
            newMediaChunk(
                representationHolder,
                dataSource,
                trackType,
                trackSelection.getSelectedFormat(),
                trackSelection.getSelectionReason(),
                trackSelection.getSelectionData(),
                C.INDEX_UNSET.toLong(), // TODO: does sabr has segment num?
                //segmentNum,
                //maxSegmentCount,
                seekTimeUs
            )
    }

    override fun onChunkLoadCompleted(chunk: Chunk) {
        if (chunk is SessionWaitChunk) {
            return // it made no request
        }

        if (chunk is InitializationChunk) {
            val trackIndex = trackSelection.indexOf(chunk.trackFormat)
            val representationHolder = representationHolders[trackIndex]
            // The null check avoids overwriting an index obtained from the manifest with one obtained
            // from the stream. If the manifest defines an index then the stream shouldn't, but in cases
            // where it does we should ignore it.
            //if (representationHolder.segmentIndex == null) {
            //    SeekMap seekMap = representationHolder.extractorWrapper.getSeekMap();
            //    if (seekMap != null) {
            //        representationHolders[trackIndex] =
            //                representationHolder.copyWithNewSegmentIndex(
            //                        new SabrWrappingSegmentIndex(
            //                                (ChunkIndex) seekMap,
            //                                representationHolder.representation.presentationTimeOffsetUs));
            //    }
            //}
            maybeWaitForInit(representationHolder)
            // What its response held, for the app's start record (see SabrInitParts): an init asked for again says why
            val sabrStream = this.sabrStream

            if (sabrStream != null) {
                SabrInitParts.put(chunk.dataSpec.uri.toString(), sabrStream.getInitResponseParts())
            }
        }
        playerTrackEmsgHandler?.onChunkLoadCompleted(chunk)
        recordSegmentStart(chunk)
        maybeWaitForLiveSegment(chunk)
        // FIX: the connection broke in the middle of the response, which ended the chunk early (see
        // SabrFragmentedMp4Adapter, SabrMatroskaAdapter). A media network that stalls is left as after a failed load.
        val responseError = this.sabrStream?.pollResponseError()
        if (responseError != null && isEndpointConnectionFailure(chunk, responseError)
            && manifest.maybeUseNextCdn(chunk.dataSpec.uri.toString())
        ) {
            Log.w(TAG, "Requesting the rest of the segment on an alternate media network")
        }
    }

    /**
     * Where the media chunk's first segment began, as its media header said, for the app (see SabrSegmentTimes): its own start was guessed
     * when it was asked for. A response can bring several segments, so it's the first one's of the response, not the format's last
     * (0FGP15AC, PR28S9PF: a start from 0:00 had its video "from 0:03.8"). One that brought none (a live stream's head wait, an answer with
     * no media) has no first header: it's no segment of its own.
     */
    private fun recordSegmentStart(chunk: Chunk) {
        val sabrStream = this.sabrStream

        val trackId = chunk.trackFormat.id
        if (chunk !is MediaChunk || chunk is SingleSampleMediaChunk || sabrStream == null || trackId == null) {
            return
        }

        val trackIndex = trackSelection.indexOf(chunk.trackFormat)
        val iTag: Int

        try {
            iTag = Integer.parseInt(trackId)
        } catch (e: NumberFormatException) {
            return
        }

        val header = sabrStream.getResponseFirstHeader(iTag)

        if (trackIndex < 0 || header == null || header === recordedSegmentHeaders[iTag]) {
            return
        }

        recordedSegmentHeaders[iTag] = header
        val startMs = sabrStream.getFirstSegmentStartMs(iTag)

        if (startMs < 0) {
            return
        }

        // In the player's time: a live stream's timeline starts at its start segment's (see SabrManifestBuilder)
        val offsetMs = representationHolders[trackIndex].representation.presentationTimeOffsetUs / 1_000
        SabrSegmentTimes.put(chunk.dataSpec.uri.toString(), startMs - offsetMs)
    }
    override fun onChunkLoadError(
        chunk: Chunk, cancelable: Boolean, loadErrorInfo: LoadErrorInfo,
        loadErrorHandlingPolicy: LoadErrorHandlingPolicy
    ): Boolean {
        val e = loadErrorInfo.exception
        val blacklistDurationMs = loadErrorHandlingPolicy.getRetryDelayMsFor(loadErrorInfo)
        val cause = e.cause

        if (cause is BrokenResponseError) {
            // What the response was, told with the error (T33S5T0B: a part id of 109 where the response began): its type, and whether it
            // came encoded or short of its length, which an engine's connection may handle unlike another's
            cause.setResponse(
                getResponseHeader(chunk, "Content-Type"), getResponseHeader(chunk, "Content-Encoding"),
                parseLength(getResponseHeader(chunk, "Content-Length")), chunk.bytesLoaded()
            )
        }

        Log.e(TAG, "Chunk load failed: " + e.message)

        // Which media server said it: what the user is told names it (see SabrStreamError#getHost)
        if (cause is SabrStreamError && chunk.dataSpec.uri != null) {
            cause.setHost(chunk.dataSpec.uri.host)
        }

        // FIX: the server asks for the player response again, e.g. as the session expires about 6 h into a video. The chunk is
        // loaded again with a new session, swapped in while the player plays what it buffered (see SabrManifest#requestSessionRefresh).
        // Before, the player was failed and the app reloaded the video: the playback stopped for about 3 s (SmartTube #6478). One
        // that can't be dropped (the player read from it) is failed as before.
        if (cause is SabrReloadPlayerError && cancelable && sabrStream != null
            && manifest.requestSessionRefresh(chunkSessionId, cause.reloadPlaybackToken)
        ) {
            Log.w(TAG, "Loading the chunk again with a new SABR session")
            resetSampleDeduplicator() // the chunk is discarded with its samples
            return true
        }

        if (cause is SabrProtocolError) {
            // What was refused, and whether with a session just fetched again: the error is parsed from the response alone
            cause.setRequest(manifest.getLastRequest(trackType), manifest.getSessionAgeMs())
        }

        // Refused with HTTP 401 or 403: the same, kept for the app by the error (see SabrRefusedRequest)
        SabrRefusedRequest.onLoadError(e, manifest.getLastRequest(trackType), manifest.getSessionAgeMs())

        // A reload request is not a transport failure. Handing it back as "handled" would
        // retry the very same request at full speed. Let it fall through to the
        // LoadErrorHandlingPolicy, which fails the load: the app reloads the video with the token.
        if (cause is SabrReloadPlayerError || cause is SabrBackoffError || cause is PoTokenError
            || cause is SabrProtocolError
        ) {
            Log.e(TAG, "SABR control signal, letting the error policy decide: " + cause.message)
            return false
        }

        if (!cancelable) {
            return false
        }
        if (chunk !is SingleSampleMediaChunk && isEndpointConnectionFailure(chunk, e)) {
            if (!ValidatedNetwork.isAvailable()) {
                // Offline: the failure says nothing about the media network, don't leave it or mark it failed
                Log.w(TAG, "No validated network, keeping the SABR media network")
                return false
            }

            if (manifest.maybeUseNextCdn(chunk.dataSpec.uri.toString())) {
                Log.w(TAG, "Retrying SABR request on an alternate media network")
                resetSampleDeduplicator() // the chunk is discarded with its samples
                return true
            }

            // All representations use the same SABR endpoint. Do not rapidly
            // blacklist qualities when the endpoint itself is unreachable.
            return false
        }
        if (playerTrackEmsgHandler != null
            && playerTrackEmsgHandler.maybeRefreshManifestOnLoadingError(chunk)
        ) {
            resetSampleDeduplicator() // the chunk is discarded with its samples
            return true
        }
        // Workaround for missing segment at the end of the period
        //if (!manifest.dynamic && chunk instanceof MediaChunk
        //        && e instanceof InvalidResponseCodeException
        //        && ((InvalidResponseCodeException) e).responseCode == 404) {
        //    RepresentationHolder representationHolder =
        //            representationHolders[trackSelection.indexOf(chunk.trackFormat)];
        //    int segmentCount = representationHolder.getSegmentCount();
        //    if (segmentCount != SabrSegmentIndex.INDEX_UNBOUNDED && segmentCount != 0) {
        //        long lastAvailableSegmentNum = representationHolder.getFirstSegmentNum() + segmentCount - 1;
        //        if (((MediaChunk) chunk).getNextChunkIndex() > lastAvailableSegmentNum) {
        //            missingLastSegment = true;
        //            return true;
        //        }
        //    }
        //}
        val blacklisted = blacklistDurationMs != C.TIME_UNSET
                && trackSelection.excludeTrack(trackSelection.indexOf(chunk.trackFormat), blacklistDurationMs)
        if (blacklisted) {
            resetSampleDeduplicator() // the chunk is discarded with its samples
        }
        return blacklisted
    }

    /**
     * The init chunk's request was answered with no init segment, and the server asked to wait: it holds the stream till a moment it
     * names (each start of a WEB stream on a DuneHD, KKSJMSQX: 0 KB, 3.6 to 4.6 s with no row, then the last 8 waits kept, asked about
     * 60 ms apart, counting down to the moment the media came). The chunk source asks for the init segment again as soon as the answer
     * ends (see getNextChunk), and each time gets the same: the next request waits what was asked for. A wait over MAX_INIT_WAIT_MS
     * fails the load instead (see SabrExtractorInput). A live stream's init too: its own wait is for its media chunks only (see
     * maybeWaitForLiveSegment), and a live stream opened at its head whose inits were answered with no init segment and a 5 s wait
     * asked again at once, 332 requests in 7.4 s, till the user left (electriceel FD9EZWET, RP4vFAkGZTU).
     */
    private fun maybeWaitForInit(representationHolder: RepresentationHolder) {
        val sabrStream = this.sabrStream
        val extractorWrapper = representationHolder.extractorWrapper
        if (sabrStream == null || extractorWrapper == null
            || extractorWrapper.getSampleFormats() != null
        ) {
            return // the init segment came
        }

        // The wait is the last one asked for: one asked before this request was made isn't its answer's
        val backoffMs = sabrStream.getBackoffTimeMs()

        if (sabrStream.getNextRequestPolicyCount() == initRequestPolicyCount || backoffMs <= 0) {
            return
        }

        val waitMs = Math.min(backoffMs.toLong(), MAX_INIT_WAIT_MS)
        nextInitLoadTimeMs = SystemClock.elapsedRealtime() + waitMs
        Log.d(TAG, "No init segment: the next init request waits " + waitMs + " ms")
    }

    /**
     * A live stream's request for the segment after its newest is answered with no media while that segment doesn't exist (at once,
     * or after the server held it a few seconds). Asked again at once, the same: requests in a loop, tens a second (seen 2026-11-15,
     * the audio track's, until the app reloaded the stream). The next one waits the backoff the server asks for (see
     * NextRequestPolicy), else a quarter of a segment.
     */
    private fun maybeWaitForLiveSegment(chunk: Chunk) {
        val sabrStream = this.sabrStream
        if (!manifest.isLive() || sabrStream == null || chunk !is MediaChunk || liveRequestItag == -1) {
            return
        }

        val itag = liveRequestItag
        liveRequestItag = -1

        // After a seek, the stream has none until one comes (see SabrStream#reset)
        if (sabrStream.hasSegmentStartTime(itag) && getLastSequenceNumber(itag) > liveRequestSequenceNumber) {
            return // a new segment came
        }

        val backoffMs = sabrStream.getBackoffTimeMs()
        val waitMs = if (backoffMs > 0) {
            Math.min(backoffMs.toLong(), MAX_LIVE_WAIT_MS)
        } else {
            Math.max(MIN_LIVE_WAIT_MS, manifest.liveSegmentTargetDurationSec * 1_000L / 4)
        }
        nextLiveLoadTimeMs = SystemClock.elapsedRealtime() + waitMs
        Log.d(TAG, "No new live segment: the next request waits " + waitMs + " ms")

        val listener = liveHeadWaitListener

        if (listener != null) {
            listener.onLiveHeadWait(trackType, waitMs)
        }
    }

    /**
     * Told when a live stream's request for the segment after its newest got none, the segment not there yet, and the next request
     * waits (see maybeWaitForLiveSegment), e.g. for the app's diagnostics: a start at the head that waited for the stream had no row
     * for it. On the loader's thread.
     */
    interface LiveHeadWaitListener {
        /**
         * @param trackType the chunk source's, e.g. C#TRACK_TYPE_VIDEO
         * @param waitMs how long the next request waits
         */
        fun onLiveHeadWait(trackType: Int, waitMs: Long)
    }

    companion object {
        private val TAG = DefaultSabrChunkSource::class.java.simpleName
        private const val END_OF_STREAM_SEEK_TOLERANCE_US = 500_000L // 0.5 seconds
        private const val NEAR_END_TOLERANCE_US = 700_000L // 0.7 seconds
        /**
         * Of a media segment, about: the first media chunk's length, before any segment of its format is received
         */
        private const val DEFAULT_SEGMENT_DURATION_MS = 5_000L
        /**
         * Of a live stream at its head, the wait for its next segment (see maybeWaitForLiveSegment)
         */
        private const val MIN_LIVE_WAIT_MS = 250L
        private const val MAX_LIVE_WAIT_MS = 10_000L
        /**
         * The longest wait the server asks for before an init request is sent again (see maybeWaitForInit): a longer one fails the load
         * (see SabrExtractorInput#MIN_SWALLOW_BACKOFF_MS)
         */
        private const val MAX_INIT_WAIT_MS = 15_000L
        @Nullable @Volatile private var liveHeadWaitListener: LiveHeadWaitListener? = null

        @JvmStatic
        fun setLiveHeadWaitListener(@Nullable listener: LiveHeadWaitListener?) {
            liveHeadWaitListener = listener
        }
        private fun isEndpointConnectionFailure(chunk: Chunk, error: Exception): Boolean {
            if (error !is IOException || error is InvalidResponseCodeException) {
                return false
            }

            // FIX: a media network that stalls in the middle of a response (read timeout) is as
            // unusable as one that doesn't answer at all. Retrying the same network keeps stalling.
            return chunk.bytesLoaded() == 0L || hasCause(error, SocketTimeoutException::class.java)
        }

        /**
         * Of the chunk's response, e.g. "application/vnd.yt-ump" for "Content-Type": null when it had none. The name in any case (OkHttp
         * tells it in lower case).
         */
        @Nullable
        private fun getResponseHeader(chunk: Chunk, name: String): String? {
            val headers = chunk.responseHeaders ?: return null

            for (header in headers.entries) {
                val value = header.value
                if (name.equals(header.key, ignoreCase = true) && value != null && value.isNotEmpty()) {
                    return value[0]
                }
            }

            return null
        }

        /**
         * -1 for none, or what isn't a number
         */
        private fun parseLength(@Nullable contentLength: String?): Long {
            if (contentLength == null) {
                return -1
            }

            try {
                return contentLength.trim().toLong()
            } catch (e: NumberFormatException) {
                return -1
            }
        }

        private fun hasCause(error: Throwable, type: Class<out Throwable>): Boolean {
            var cause: Throwable? = error
            while (cause != null) {
                if (type.isInstance(cause)) {
                    return true
                }
                cause = cause.cause
            }

            return false
        }

        private fun createAudioSelection(trackType: Int, trackSelection: ExoTrackSelection): AudioSelector? {
            if (trackType != C.TRACK_TYPE_AUDIO) {
                return null
            }

            val selectedFormat = trackSelection.getSelectedFormat()

            return AudioSelector("selected_audio", false, selectedFormat)
        }

        private fun createVideoSelection(trackType: Int, trackSelection: ExoTrackSelection): VideoSelector? {
            if (trackType != C.TRACK_TYPE_VIDEO) {
                return null
            }

            val selectedFormat = trackSelection.getSelectedFormat()

            return VideoSelector("selected_video", false, selectedFormat)
        }

        private fun createCaptionSelection(trackType: Int, trackSelection: ExoTrackSelection): CaptionSelector? {
            if (trackType != C.TRACK_TYPE_TEXT) {
                return null
            }

            val selectedFormat = trackSelection.getSelectedFormat()

            return CaptionSelector("selected_caption", false, selectedFormat)
        }

        private fun createFormatSelector(trackType: Int, trackSelection: ExoTrackSelection): FormatSelector {
            val selectedFormat = trackSelection.getSelectedFormat()

            return when (trackType) {
                C.TRACK_TYPE_AUDIO -> FormatSelector("selected_audio", false, selectedFormat)
                C.TRACK_TYPE_VIDEO -> FormatSelector("selected_video", false, selectedFormat)
                C.TRACK_TYPE_TEXT -> FormatSelector("selected_caption", false, selectedFormat)
                else -> throw IllegalStateException("Unknown track type")
            }
        }
    }

    /**
     * Of a live stream with short segments: the request for the next segment is served by its response asked for ahead, if any, and
     * the ones after it are asked for, up to the head (see SabrLivePrefetcher)
     *
     * @return the data source of the chunk's request
     */
    private fun maybePrefetch(trackType: Int, iTag: Int, isSeek: Boolean): DataSource {
        val prefetcher = livePrefetcher ?: return dataSource
        val sabrStream = this.sabrStream ?: return dataSource

        if (isSeek) {
            prefetcher.clear() // another time
            liveSegmentsPerResponse = 1
            livePrefetchSequenceNumber = -1

            // A retry at the head waits (see newMediaChunk): nothing after it exists yet. Nor of 1 s segments: a response holds the
            // ones after the one asked for too (see prefetchAhead), so the seek's own brings the next ones, and asking for them as well
            // would load them twice while the start waits
            if (nextLiveLoadTimeMs != C.TIME_UNSET || manifest.liveSegmentTargetDurationSec < 2) {
                return dataSource
            }

            // Which segment the seek brings first isn't known till it comes. Its number isn't worked out from the target's time: the
            // head's time isn't known here, and from the target duration alone the number drifts (2 s segments of a 29.97 fps stream
            // are 2.002 s), while one off asks for a segment the player doesn't read. The ones after it are asked for as soon as its
            // header is read, while its media loads, not once the chunk is loaded: a live start fetched the 2 s segments it needed one
            // after another, at about a second or more each (CQHM6BGP hMzTblhfTvc: ready at 4068 ms, after a second audio segment
            // that took 1771 ms).
            val seekManifest = manifest
            val bitrate = trackSelection.getSelectedFormat().bitrate
            return SabrLivePrefetcher.FirstSegmentDataSource(
                dataSource,
                object : SabrLivePrefetcher.FirstSegmentDataSource.Check {
                    override fun run(): Boolean {
                        return prefetchAfterFirstSegment(prefetcher, seekManifest, trackType, iTag, bitrate)
                    }
                }
            )
        }

        val last = sabrStream.getInitializedFormat(iTag)

        if (last == null || !sabrStream.hasSegmentStartTime(iTag) || !last.hasSequenceNumber()) {
            return dataSource
        }

        updateLiveSegmentsPerResponse(last.sequenceNumber.toLong())
        val chunkDataSource = prefetcher.dataSourceFor(iTag, last.sequenceNumber + 1L, dataSource)
        val targetDurationMs = manifest.liveSegmentTargetDurationSec * 1_000L
        val segmentsPerResponse = liveSegmentsPerResponse
        val maxPrefetchBytes = SabrLivePrefetcher.getMaxResponseBytes(
            trackSelection.getSelectedFormat().bitrate, targetDurationMs, segmentsPerResponse
        )
        // The one after last is the player's own request
        prefetchAhead(prefetcher, manifest, trackType, iTag, last, 1, segmentsPerResponse, maxPrefetchBytes)

        return chunkDataSource
    }

    /**
     * On a seek's chunk's loading thread, before each read (see SabrLivePrefetcher.FirstSegmentDataSource): once the seek's first
     * segment came, the ones after it are asked for, the player's next request first
     *
     * @return whether it came
     */
    private fun prefetchAfterFirstSegment(
        prefetcher: SabrLivePrefetcher, manifest: SabrManifest, trackType: Int, iTag: Int,
        bitrate: Int
    ): Boolean {
        val stream = Assertions.checkNotNull(sabrStream)
        // Its header, read before its media: the segment ended only at its MEDIA_END, about when the player asks for the next itself
        val first = stream.getNewestLiveHeader(iTag)

        if (first == null || !first.hasSequenceNumber()) {
            return false
        }

        val maxPrefetchBytes =
            SabrLivePrefetcher.getMaxResponseBytes(bitrate, manifest.liveSegmentTargetDurationSec * 1_000L, 1)
        prefetchAhead(prefetcher, manifest, trackType, iTag, first, 0, 1, maxPrefetchBytes)

        return true
    }

    /**
     * Asks for PREFETCH_COUNT segments after the newest one received, none past the head
     *
     * @param firstStep of the first one asked for, in responses past the one after last: 0 for that one
     */
    private fun prefetchAhead(
        prefetcher: SabrLivePrefetcher, manifest: SabrManifest, trackType: Int, iTag: Int, last: MediaHeader,
        firstStep: Int, segmentsPerResponse: Int, maxPrefetchBytes: Int
    ) {
        val head = Assertions.checkNotNull(sabrStream).getLiveHeadSequenceNumber()
        val targetDurationMs = manifest.liveSegmentTargetDurationSec * 1_000L

        for (k in firstStep until firstStep + SabrLivePrefetcher.PREFETCH_COUNT) {
            // A response holds the segments after the one asked for too (3 behind the head of a 1 s stream): the ones asked for ahead
            // are as far apart. One by one, each segment came in 3 responses, and 2 of them weren't read: 3x the bytes for as long as
            // the player stayed behind the head (2026-11-15).
            val offset = k.toLong() * segmentsPerResponse
            val sequenceNumber = last.sequenceNumber + 1L + offset

            if (head < 0 || sequenceNumber > head) {
                break // a later one would be held until it exists
            }

            // As if the segment before it were the newest one received: its number, and its start about where it should be
            val before = last.toBuilder()
                .setSequenceNumber((sequenceNumber - 1).toInt())
                .setStartMs(last.startMs + offset * targetDurationMs)
                .build()
            val dataSpec = DataSpec.Builder()
                .setUri(Uri.parse(manifest.getRequestUrl(trackType)))
                .setHttpMethod(DataSpec.HTTP_METHOD_POST)
                .setHttpBody(manifest.createLiveRequestAfter(trackType, before).toByteArray())
                .setHttpRequestHeaders(sabrHeaders)
                .build()
            prefetcher.prefetch(iTag, sequenceNumber, dataSpec, maxPrefetchBytes)
        }
    }

    /**
     * The segments the last chunk brought: since the last chunk was made, one loaded (a track loads one at a time). One that brought
     * none (failed, or at the head) says nothing.
     */
    private fun updateLiveSegmentsPerResponse(lastSequenceNumber: Long) {
        val previous = livePrefetchSequenceNumber
        livePrefetchSequenceNumber = lastSequenceNumber

        if (previous != -1L && lastSequenceNumber > previous) {
            liveSegmentsPerResponse = Math.min(lastSequenceNumber - previous, SabrLivePrefetcher.MAX_SEGMENTS_PER_RESPONSE.toLong()).toInt()
        }
    }

    private fun getLastSequenceNumber(itag: Int): Long {
        val mediaHeader = sabrStream?.getInitializedFormat(itag)

        return if (mediaHeader != null && mediaHeader.hasSequenceNumber()) mediaHeader.sequenceNumber.toLong() else -1
    }

    private fun resetSampleDeduplicator() {
        sampleDeduplicator?.reset()
    }

    /**
     * A request with no answer in a while, not even its headers, sent again before the engine's timeouts (an init request, or the first
     * media request after a seek, see the app's SabrInitRetryDataSource): on the stream's next host, as a load that failed to connect
     * moves there (see onChunkLoadError), and the next requests go there as well, the other track's too. Sent again on the same host, it
     * hung as the first did: both init requests of GCGHXXNM lU4CBJN8QJc and F9roB6vIFBw hung on server 1 (connect 5005 ms, TLS 4044 ms)
     * where server 2 answered in 92-137 ms, and AX3FKJJ1 12-06 14:21's second try was held with the first on server 1 for 3.9 s.
     * Offline, the failure says nothing about the host: it's sent again where it was. On the load's thread.
     *
     * @return its URL on the host the stream moved to, null for none
     */
    @Nullable
    private fun moveToNextHost(unansweredUrl: String): String? {
        val manifest = this.manifest

        if (sabrStream == null || !ValidatedNetwork.isAvailable() || !manifest.maybeUseNextCdn(unansweredUrl)) {
            return null
        }

        // A new request number, as each request has
        val url = manifest.getRequestUrl(trackType)
        val host = GoogleVideoHosts.getHost(url)

        return if (host != null && !host.equals(GoogleVideoHosts.getHost(unansweredUrl), ignoreCase = true)) url else null
    }

    private fun getRepresentations(): ArrayList<Representation> {
        val manifestAdaptationSets = manifest.getPeriod(periodIndex).adaptationSets
        val representations = ArrayList<Representation>()
        for (adaptationSetIndex in adaptationSetIndices) {
            representations.addAll(manifestAdaptationSets[adaptationSetIndex].representations)
        }
        return representations
    }

    private fun resolveTimeToLiveEdgeUs(playbackPositionUs: Long): Long {
        val resolveTimeToLiveEdgePossible = manifest.dynamic && liveEdgeTimeUs != C.TIME_UNSET
        return if (resolveTimeToLiveEdgePossible) liveEdgeTimeUs - playbackPositionUs else C.TIME_UNSET
    }

    private fun getNowUnixTimeUs(): Long {
        return if (elapsedRealtimeOffsetMs != 0L) {
            (SystemClock.elapsedRealtime() + elapsedRealtimeOffsetMs) * 1000
        } else {
            System.currentTimeMillis() * 1000
        }
    }
    //private long getSegmentNum(
    //        RepresentationHolder representationHolder,
    //        @Nullable MediaChunk previousChunk,
    //        long loadPositionUs,
    //        long firstAvailableSegmentNum,
    //        long lastAvailableSegmentNum) {
    //    return previousChunk != null
    //            ? previousChunk.getNextChunkIndex()
    //            : Util.constrainValue(
    //            representationHolder.getSegmentNum(loadPositionUs),
    //            firstAvailableSegmentNum,
    //            lastAvailableSegmentNum);
    //}

    //private void updateLiveEdgeTimeUs(
    //        RepresentationHolder representationHolder, long lastAvailableSegmentNum) {
    //    liveEdgeTimeUs = manifest.dynamic
    //            ? representationHolder.getSegmentEndTimeUs(lastAvailableSegmentNum) : C.TIME_UNSET;
    //}

    @SuppressLint("WrongConstant") // Our own flags (see SabrChunkSource): lint only knows Media3's DataSpec flags
    protected open fun newInitializationChunk(
        representationHolder: RepresentationHolder,
        dataSource: DataSource,
        trackFormat: Format,
        trackSelectionReason: Int,
        trackSelectionData: Any?,
        initializationUri: RangedUri?,
        indexUri: RangedUri?
    ): Chunk {
        //RangedUri requestUri;
        //String baseUrl = representationHolder.representation.baseUrl;
        //baseUrl = Utils.updateQuery(baseUrl, "rn", sabrStream.getIncSabrRequestNumber());
        //if (initializationUri != null) {
        //    // It's common for initialization and index data to be stored adjacently. Attempt to merge
        //    // the two requests together to request both at once.
        //    requestUri = initializationUri.attemptMerge(indexUri, baseUrl);
        //    if (requestUri == null) {
        //        requestUri = initializationUri;
        //    }
        //} else {
        //    requestUri = indexUri;
        //}
        // NOTE: first protobuf request (before the video start off)
        // MOD: add protobuf data
        //DataSpec dataSpec = new DataSpec(requestUri.resolveUri(baseUrl), requestUri.start,
        //        requestUri.length, representationHolder.representation.getCacheKey());
        chunkSessionId = manifest.getSessionId() // before the request is made: one swapped in meanwhile is the next one's
        val dataSpec = DataSpec.Builder()
            .setUri(Uri.parse(manifest.getRequestUrl(trackType)))
            .setHttpMethod(DataSpec.HTTP_METHOD_POST)
            .setHttpBody(manifest.createVideoPlaybackAbrRequest(trackType, true).toByteArray())
            .setKey(representationHolder.representation.getCacheKey())
            // An init request (e.g. for the app's data source that sends one again when its first try doesn't answer)
            .setFlags(SabrChunkSource.FLAG_INITIALIZATION)
            .setHttpRequestHeaders(sabrHeaders)
            .build()
        Log.e(TAG, "Load init chunk: track=" + trackType + ", rn=" + manifest.getSabrRequestNumber())

        val sabrStream = this.sabrStream
        if (sabrStream != null) {
            sabrStream.setInitRequest(true) // read up to the init segment only (see SabrExtractorInput)
            initRequestPolicyCount = sabrStream.getNextRequestPolicyCount()
        }

        // The server asked to wait before it's asked again (see maybeWaitForInit). The chunk is loaded now, its request waits.
        var chunkDataSource: DataSource = dataSource
        if (nextInitLoadTimeMs != C.TIME_UNSET) {
            chunkDataSource = DelayedOpenDataSource(dataSource, nextInitLoadTimeMs)
            nextInitLoadTimeMs = C.TIME_UNSET
        }

        return InitializationChunk(
            chunkDataSource, dataSpec, trackFormat,
            trackSelectionReason, trackSelectionData, representationHolder.extractorWrapper!!
        )
    }

    @SuppressLint("WrongConstant")
    protected open fun newMediaChunk(
        representationHolder: RepresentationHolder,
        dataSource: DataSource,
        trackType: Int,
        trackFormat: Format,
        trackSelectionReason: Int,
        trackSelectionData: Any?,
        firstSegmentNum: Long,
        //int maxSegmentCount,
        seekTimeUs: Long
    ): Chunk {
        val representation = representationHolder.representation
        val extractorWrapper = representationHolder.extractorWrapper
        if (extractorWrapper == null) {
            val visitorCookie = manifest.visitorCookie
            val dataSpec = DataSpec.Builder()
                .setUri(Uri.parse(representation.baseUrl))
                .setHttpMethod(DataSpec.HTTP_METHOD_GET)
                .setKey(representation.getCacheKey())
                .setHttpRequestHeaders(
                    if (visitorCookie != null)
                        mapOf("Cookie" to visitorCookie)
                    else
                        emptyMap()
                )
                .build()
            return SingleSampleMediaChunk(
                dataSource, dataSpec, trackFormat, trackSelectionReason, trackSelectionData,
                0, representationHolder.periodDurationUs, 0, trackType, trackFormat
            )
        }

        val sabrStream = Assertions.checkNotNull(this.sabrStream)
        sabrStream.setInitRequest(false)
        // A canceled load's (its call aborted by the seek, "Socket closed", see CancelableCalls in the app): not the new chunk's, whose
        // completion would take it as its own, and leave the media network for a chunk that came empty
        sabrStream.pollResponseError()
        val isInit = nexChunkIdx == -1
        val formatId = formatSelector.getSelectedFormatId()
        val iTag = if (formatId != null) formatId.itag else -1

        // FIX: seek backwards does infinite loading after 60 second but the buffer is full
        val isSeek = seekTimeUs != C.TIME_UNSET // same condition used for seekTimeUs
        if (isSeek) {
            sabrStream.reset(iTag)
            nexChunkIdx = -1 // or whatever "post-init" value newMediaChunk expects
        }

        // Old code
        //if (nexChunkIdx == -1) {
        //    sabrStream.reset(iTag);
        //}

        nexChunkIdx++

        //long startTimeMs = sabrStream.getSegmentStartTimeMs(trackType);
        //long durationMs = sabrStream.getSegmentDurationMs(trackType);
        val startTimeMs = sabrStream.getSegmentStartTimeMs(iTag)
        var durationMs = sabrStream.getSegmentDurationMs(iTag)

        // FIX: no media segment of the format received yet (the init chunk stops at its init segment, see SabrExtractorInput):
        // the first media chunk is given a segment's length. Unset times overflow the buffered duration the player computes from
        // them, and it never loads the video again.
        if (durationMs <= 0) {
            // A live stream's is its segment length: its init chunk stops at its first sample (see SabrExtractorInput), before the
            // media segment that told it. 5 s for 1-2 s segments read 3 s buffered that weren't, and the player started on them.
            durationMs = if (manifest.isLive() && manifest.liveSegmentTargetDurationSec > 0)
                manifest.liveSegmentTargetDurationSec * 1_000L else DEFAULT_SEGMENT_DURATION_MS
        }

        val isSabrTimeSet = startTimeMs >= 0 && durationMs > 0

        // The server's times are the media's: a live stream's timeline starts at its start segment's (see SabrManifestBuilder), a
        // video's at 0
        val presentationTimeOffsetUs = representation.presentationTimeOffsetUs
        var startTimeUs = if (isSabrTimeSet) startTimeMs * 1_000L - presentationTimeOffsetUs else C.TIME_UNSET

        // FIX: of a live stream, with no segment of the format received since the seek (see SabrStream#reset): the time asked for,
        // not the media's 0, which is far before the timeline's start (a negative buffered duration)
        if (presentationTimeOffsetUs != 0L && !sabrStream.hasSegmentStartTime(iTag)) {
            val requestedTimeUs = if (seekTimeUs != C.TIME_UNSET) seekTimeUs else pendingSeekTimeUs
            // FIX: just before it, not at it. A seek's first chunk that starts at the reset position is taken by ChunkSampleStream for a
            // reset to a chunk boundary, and the samples before the position aren't marked decode-only (see
            // ChunkSampleStream#continueLoading). The segment that comes holds the position, it starts before it: its video from the
            // keyframe was rendered late and dropped, the picture behind the audio till it caught up (SGR8A33E #4: a 4K60 live start's
            // first 10.5 s showed 481 frames and dropped 275, 2 s more video than it played).
            startTimeUs = if (requestedTimeUs != C.TIME_UNSET && requestedTimeUs > 0) requestedTimeUs - 1 else 0
        }

        val endTimeUs = if (isSabrTimeSet) startTimeUs + durationMs * 1_000L else C.TIME_UNSET
        val clippedEndTimeUs = C.TIME_UNSET
        val segmentCount = C.INDEX_UNSET // TODO: replace with SABR value?
        //long startTimeUs = representationHolder.getSegmentStartTimeUs(firstSegmentNum);
        //RangedUri segmentUri = representationHolder.getSegmentUrl(firstSegmentNum);
        //String baseUrl = representation.baseUrl;
        //baseUrl = Utils.updateQuery(baseUrl, "rn", sabrStream.getIncSabrRequestNumber());

        val sessionId = manifest.getSessionId() // before the request is made: one swapped in meanwhile is the next one's
        if (sessionId != chunkSessionId && livePrefetcher != null) {
            livePrefetcher?.clear() // asked for with the session before
        }
        chunkSessionId = sessionId

        // A live stream at its head: the next segment doesn't exist yet. The chunk is loaded now, its request waits: a chunk source
        // that gives none isn't asked again until a load ends (the player stalled). Also a seek retried after an answer with no media
        // (see getNextChunk): the seek's target may be the head's next segment.
        var chunkDataSource = maybePrefetch(trackType, iTag, isSeek)
        if (nextLiveLoadTimeMs != C.TIME_UNSET) {
            if (chunkDataSource === dataSource) {
                chunkDataSource = DelayedOpenDataSource(dataSource, nextLiveLoadTimeMs)
            }
            nextLiveLoadTimeMs = C.TIME_UNSET
        }

        val dataSpec = DataSpec.Builder()
            .setUri(Uri.parse(manifest.getRequestUrl(trackType)))
            .setHttpMethod(DataSpec.HTTP_METHOD_POST)
            .setHttpBody(
                manifest.createVideoPlaybackAbrRequest(
                    trackType, false,
                    if (seekTimeUs != C.TIME_UNSET) seekTimeUs + presentationTimeOffsetUs else C.TIME_UNSET
                ).toByteArray()
            )
            .setKey(representation.getCacheKey())
            // The first after a seek, which the playback waits for: sent again when it isn't answered soon, as an init request is
            // (see the app's SabrInitRetryDataSource). Q3MW53RV #1: both loads after a seek stayed unopened for 6.8 s and 9.6 s,
            // and the stall was called 21 s in. Not a live stream's: its server may hold a request at its head till the segment
            // exists (see maybeWaitForLiveSegment), which isn't a host that doesn't answer. A video's comes as fast as the
            // connection goes, and one that crawls may be ended where it got to (see the app's CrawlCutDataSource).
            .setFlags(if (manifest.isLive()) 0 else SabrChunkSource.FLAG_MEDIA_AT_LINE_SPEED or (if (isSeek) SabrChunkSource.FLAG_AFTER_SEEK else 0))
            .setHttpRequestHeaders(sabrHeaders)
            .build()
        if (manifest.isLive()) {
            liveRequestItag = iTag
            liveRequestSequenceNumber = if (!isSeek && sabrStream.hasSegmentStartTime(iTag)) getLastSequenceNumber(iTag) else -1L
        }

        val sampleOffsetUs = -presentationTimeOffsetUs
        Log.e(
            TAG, "Load media chunk: track=" + trackType + ", rn=" + manifest.getSabrRequestNumber()
                    + ", startTimeMs=" + startTimeMs + ", backoffTimeMs=" + sabrStream.getBackoffTimeMs()
        )
        return object : ContainerMediaChunk(
            chunkDataSource,
            dataSpec,
            trackFormat,
            trackSelectionReason,
            trackSelectionData,
            startTimeUs,
            endTimeUs,
            seekTimeUs,
            clippedEndTimeUs,
            firstSegmentNum,
            segmentCount,
            sampleOffsetUs,
            extractorWrapper
        ) {
            override fun getTrackOutputProvider(output: BaseMediaChunkOutput): ChunkExtractor.TrackOutputProvider {
                // FIX: a response that ends mid-segment makes the server send that segment again
                return if (sampleDeduplicator != null) sampleDeduplicator.wrap(this, output) else output
            }
        }

        //if (representationHolder.extractorWrapper == null) {
        //    long endTimeUs = representationHolder.getSegmentEndTimeUs(firstSegmentNum);
        //    DataSpec dataSpec = new DataSpec(segmentUri.resolveUri(baseUrl),
        //            segmentUri.start, segmentUri.length, representation.getCacheKey());
        //    return new SingleSampleMediaChunk(dataSource, dataSpec, trackFormat, trackSelectionReason,
        //            trackSelectionData, startTimeUs, endTimeUs, firstSegmentNum, trackType, trackFormat);
        //} else {
        //    int segmentCount = 1;
        //    for (int i = 1; i < maxSegmentCount; i++) {
        //        RangedUri nextSegmentUri = representationHolder.getSegmentUrl(firstSegmentNum + i);
        //        RangedUri mergedSegmentUri = segmentUri.attemptMerge(nextSegmentUri, baseUrl);
        //        if (mergedSegmentUri == null) {
        //            // Unable to merge segment fetches because the URIs do not merge.
        //            break;
        //        }
        //        segmentUri = mergedSegmentUri;
        //        segmentCount++;
        //    }
        //    long endTimeUs = representationHolder.getSegmentEndTimeUs(firstSegmentNum + segmentCount - 1);
        //    long periodDurationUs = representationHolder.periodDurationUs;
        //    long clippedEndTimeUs =
        //            periodDurationUs != C.TIME_UNSET && periodDurationUs <= endTimeUs
        //                    ? periodDurationUs
        //                    : C.TIME_UNSET;
        //    // NOTE: next protobuf requests (during the playback)
        //    // MOD: add protobuf data
        //    //DataSpec dataSpec = new DataSpec(segmentUri.resolveUri(baseUrl),
        //    //        segmentUri.start, segmentUri.length, representation.getCacheKey());
        //    int sabrRequestNumber = sabrStream.getIncSabrRequestNumber();
        //    DataSpec dataSpec = new DataSpec(
        //            segmentUri.resolveUri(baseUrl),
        //            DataSpec.HTTP_METHOD_POST,
        //            sabrStream.buildInitVideoPlaybackAbrRequest(trackType).toByteArray(),
        //            0, 0, C.LENGTH_UNSET,
        //            //segmentUri.start,
        //            //segmentUri.start,
        //            //segmentUri.length,
        //            representation.getCacheKey(),
        //            0,
        //            sabrHeaders);
        //    long sampleOffsetUs = -representation.presentationTimeOffsetUs;
        //    return new ContainerMediaChunk(
        //            dataSource,
        //            dataSpec,
        //            trackFormat,
        //            trackSelectionReason,
        //            trackSelectionData,
        //            startTimeUs,
        //            endTimeUs,
        //            seekTimeUs,
        //            clippedEndTimeUs,
        //            firstSegmentNum,
        //            segmentCount,
        //            sampleOffsetUs,
        //            representationHolder.extractorWrapper);
        //}
    }
    /**
     * Loaded while a new session is asked for (see SabrManifest#requestSessionRefresh): it makes no request, and ends once the session
     * is in or the ask failed. The next chunk is then made with what there is. A chunk source that gives no chunk isn't asked again
     * until a load ends, and the track would load no more.
     */
    /* package */ internal class SessionWaitChunk(
        dataSource: DataSource,
        trackFormat: Format,
        trackSelectionReason: Int,
        @Nullable trackSelectionData: Any?,
        private val manifest: SabrManifest
    ) : Chunk(
        dataSource, DataSpec(Uri.EMPTY), C.DATA_TYPE_UNKNOWN, trackFormat, trackSelectionReason, trackSelectionData,
        C.TIME_UNSET, C.TIME_UNSET, null
    ) {
        @Volatile
        private var canceled = false

        override fun cancelLoad() {
            canceled = true
        }

        override fun load() {
            // It times out (see SabrManifest#isSessionRefreshPending)
            try {
                while (!canceled && manifest.isSessionRefreshPending()) {
                    Thread.sleep(POLL_MS)
                }
            } catch (e: InterruptedException) {
                // Canceled (the loader interrupts its thread), e.g. by a seek
                Thread.currentThread().interrupt()
            }
        }

        private companion object {
            private const val POLL_MS = 50L
        }
    }

    /**
     * Opens no earlier than a time (elapsed realtime): a live stream's request for a segment that doesn't exist yet (see
     * maybeWaitForLiveSegment), or an init request the server asked to wait for (see maybeWaitForInit). The wait ends early when the
     * load is canceled (the loader interrupts its thread).
     */
    /* package */ internal class DelayedOpenDataSource(
        private val upstream: DataSource,
        private val openNotBeforeMs: Long
    ) : DataSource {
        override fun addTransferListener(transferListener: TransferListener) {
            upstream.addTransferListener(transferListener)
        }

        @Throws(IOException::class)
        override fun open(dataSpec: DataSpec): Long {
            val waitMs = openNotBeforeMs - SystemClock.elapsedRealtime()

            if (waitMs > 0) {
                try {
                    Thread.sleep(waitMs)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw InterruptedIOException("Canceled while waiting to send the request")
                }
            }

            return upstream.open(dataSpec)
        }

        @Throws(IOException::class)
        override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
            return upstream.read(buffer, offset, readLength)
        }

        @Nullable
        override fun getUri(): Uri? {
            return upstream.getUri()
        }

        override fun getResponseHeaders(): MutableMap<String, MutableList<String>> {
            return upstream.getResponseHeaders()
        }

        @Throws(IOException::class)
        override fun close() {
            upstream.close()
        }
    }

    /** Holds information about a snapshot of a single {@link Representation}. */
    protected class RepresentationHolder internal constructor(
        internal val periodDurationUs: Long,
        @JvmField val representation: Representation,
        @JvmField internal val extractorWrapper: ChunkExtractorWrapper?,
        private val segmentNumShift: Long
        //@Nullable SabrSegmentIndex segmentIndex
    ) {

        /* package */ internal constructor(
            periodDurationUs: Long,
            trackType: Int,
            representation: Representation,
            enableEventMessageTrack: Boolean,
            closedCaptionFormats: List<Format>,
            playerEmsgTrackOutput: TrackOutput?,
            sabrStream: SabrStream?
        ) : this(
            periodDurationUs,
            representation,
            createExtractorWrapper(
                trackType,
                representation,
                enableEventMessageTrack,
                closedCaptionFormats,
                playerEmsgTrackOutput,
                sabrStream
            ),
            /* segmentNumShift= */ 0
            //representation.getIndex()
        )

        @CheckResult
        /* package */ internal open fun copyWithNewRepresentation(
            newPeriodDurationUs: Long, newRepresentation: Representation
        ): RepresentationHolder {
            return RepresentationHolder(
                newPeriodDurationUs, newRepresentation, extractorWrapper, segmentNumShift
            )

            //SabrSegmentIndex oldIndex = representation.getIndex();
            //SabrSegmentIndex newIndex = newRepresentation.getIndex();

            //if (oldIndex == null) {
            //    // Segment numbers cannot shift if the index isn't defined by the manifest.
            //    return new RepresentationHolder(
            //            newPeriodDurationUs, newRepresentation, extractorWrapper, segmentNumShift, oldIndex);
            //}
            //
            //if (!oldIndex.isExplicit()) {
            //    // Segment numbers cannot shift if the index isn't explicit.
            //    return new RepresentationHolder(
            //            newPeriodDurationUs, newRepresentation, extractorWrapper, segmentNumShift, newIndex);
            //}
            //
            //int oldIndexSegmentCount = oldIndex.getSegmentCount(newPeriodDurationUs);
            //if (oldIndexSegmentCount == 0) {
            //    // Segment numbers cannot shift if the old index was empty.
            //    return new RepresentationHolder(
            //            newPeriodDurationUs, newRepresentation, extractorWrapper, segmentNumShift, newIndex);
            //}
            //
            //long oldIndexFirstSegmentNum = oldIndex.getFirstSegmentNum();
            //long oldIndexStartTimeUs = oldIndex.getTimeUs(oldIndexFirstSegmentNum);
            //long oldIndexLastSegmentNum = oldIndexFirstSegmentNum + oldIndexSegmentCount - 1;
            //long oldIndexEndTimeUs =
            //        oldIndex.getTimeUs(oldIndexLastSegmentNum)
            //                + oldIndex.getDurationUs(oldIndexLastSegmentNum, newPeriodDurationUs);
            //long newIndexFirstSegmentNum = newIndex.getFirstSegmentNum();
            //long newIndexStartTimeUs = newIndex.getTimeUs(newIndexFirstSegmentNum);
            //long newSegmentNumShift = segmentNumShift;
            //if (oldIndexEndTimeUs == newIndexStartTimeUs) {
            //    // The new index continues where the old one ended, with no overlap.
            //    newSegmentNumShift += oldIndexLastSegmentNum + 1 - newIndexFirstSegmentNum;
            //} else if (oldIndexEndTimeUs < newIndexStartTimeUs) {
            //    // There's a gap between the old index and the new one which means we've slipped behind the
            //    // live window and can't proceed.
            //    throw new BehindLiveWindowException();
            //} else if (newIndexStartTimeUs < oldIndexStartTimeUs) {
            //    // The new index overlaps with (but does not have a start position contained within) the old
            //    // index. This can only happen if extra segments have been added to the start of the index.
            //    newSegmentNumShift -=
            //            newIndex.getSegmentNum(oldIndexStartTimeUs, newPeriodDurationUs)
            //                    - oldIndexFirstSegmentNum;
            //} else {
            //    // The new index overlaps with (and has a start position contained within) the old index.
            //    newSegmentNumShift +=
            //            oldIndex.getSegmentNum(newIndexStartTimeUs, newPeriodDurationUs)
            //                    - newIndexFirstSegmentNum;
            //}
            //return new RepresentationHolder(
            //        newPeriodDurationUs, newRepresentation, extractorWrapper, newSegmentNumShift, newIndex);
        }

        //@CheckResult
        //    /* package */ RepresentationHolder copyWithNewSegmentIndex(SabrSegmentIndex segmentIndex) {
        //    return new RepresentationHolder(
        //            periodDurationUs, representation, extractorWrapper, segmentNumShift, segmentIndex);
        //}

        //public long getFirstSegmentNum() {
        //    return segmentIndex.getFirstSegmentNum() + segmentNumShift;
        //}
        //
        //public int getSegmentCount() {
        //    return segmentIndex.getSegmentCount(periodDurationUs);
        //}
        //
        //public long getSegmentStartTimeUs(long segmentNum) {
        //    return segmentIndex.getTimeUs(segmentNum - segmentNumShift);
        //}
        //
        //public long getSegmentEndTimeUs(long segmentNum) {
        //    return getSegmentStartTimeUs(segmentNum)
        //            + segmentIndex.getDurationUs(segmentNum - segmentNumShift, periodDurationUs);
        //}
        //
        //public long getSegmentNum(long positionUs) {
        //    return segmentIndex.getSegmentNum(positionUs, periodDurationUs) + segmentNumShift;
        //}
        //
        //public RangedUri getSegmentUrl(long segmentNum) {
        //    return segmentIndex.getSegmentUrl(segmentNum - segmentNumShift);
        //}

        //public long getFirstAvailableSegmentNum(
        //        SabrManifest manifest, int periodIndex, long nowUnixTimeUs) {
        //    if (getSegmentCount() == SabrSegmentIndex.INDEX_UNBOUNDED
        //            && manifest.timeShiftBufferDepthMs != C.TIME_UNSET) {
        //        // The index is itself unbounded. We need to use the current time to calculate the range of
        //        // available segments.
        //        long liveEdgeTimeUs = nowUnixTimeUs - C.msToUs(manifest.availabilityStartTimeMs);
        //        long periodStartUs = C.msToUs(manifest.getPeriod(periodIndex).startMs);
        //        long liveEdgeTimeInPeriodUs = liveEdgeTimeUs - periodStartUs;
        //        long bufferDepthUs = C.msToUs(manifest.timeShiftBufferDepthMs);
        //        return Math.max(
        //                getFirstSegmentNum(), getSegmentNum(liveEdgeTimeInPeriodUs - bufferDepthUs));
        //    }
        //    return getFirstSegmentNum();
        //}
        //
        //public long getLastAvailableSegmentNum(
        //        SabrManifest manifest, int periodIndex, long nowUnixTimeUs) {
        //    int availableSegmentCount = getSegmentCount();
        //    if (availableSegmentCount == SabrSegmentIndex.INDEX_UNBOUNDED) {
        //        // The index is itself unbounded. We need to use the current time to calculate the range of
        //        // available segments.
        //        long liveEdgeTimeUs = nowUnixTimeUs - C.msToUs(manifest.availabilityStartTimeMs);
        //        long periodStartUs = C.msToUs(manifest.getPeriod(periodIndex).startMs);
        //        long liveEdgeTimeInPeriodUs = liveEdgeTimeUs - periodStartUs;
        //        // getSegmentNum(liveEdgeTimeInPeriodUs) will not be completed yet, so subtract one to get
        //        // the index of the last completed segment.
        //        return getSegmentNum(liveEdgeTimeInPeriodUs) - 1;
        //    }
        //    return getFirstSegmentNum() + availableSegmentCount - 1;
        //}

        companion object {
            private fun mimeTypeIsWebm(mimeType: String): Boolean {
                return mimeType.startsWith(MimeTypes.VIDEO_WEBM) || mimeType.startsWith(MimeTypes.AUDIO_WEBM)
                        || mimeType.startsWith(MimeTypes.APPLICATION_WEBM)
            }

            private fun mimeTypeIsRawText(mimeType: String): Boolean {
                return MimeTypes.isText(mimeType) || MimeTypes.APPLICATION_TTML == mimeType
            }

            internal fun needsExtractor(representation: Representation): Boolean {
                val containerMimeType = representation.format.containerMimeType
                return containerMimeType != null && !mimeTypeIsRawText(containerMimeType)
            }

            @Nullable
            private fun createExtractorWrapper(
                trackType: Int,
                representation: Representation,
                enableEventMessageTrack: Boolean,
                closedCaptionFormats: List<Format>,
                playerEmsgTrackOutput: TrackOutput?,
                sabrStream: SabrStream?
            ): ChunkExtractorWrapper? {
                val containerMimeType = representation.format.containerMimeType
                if (!needsExtractor(representation)) {
                    return null
                }

                // MOD: replaced with SabrExtractor
                //Extractor extractor;
                //if (MimeTypes.APPLICATION_RAWCC.equals(containerMimeType)) {
                //    extractor = new RawCcExtractor(representation.format);
                //} else if (mimeTypeIsWebm(containerMimeType)) {
                //    extractor = new MatroskaExtractor(MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES);
                //} else {
                //    int flags = 0;
                //    if (enableEventMessageTrack) {
                //        flags |= FragmentedMp4Extractor.FLAG_ENABLE_EMSG_TRACK;
                //    }
                //    extractor =
                //            new FragmentedMp4Extractor(
                //                    flags, null, null, null, closedCaptionFormats, playerEmsgTrackOutput);
                //}

                //Extractor extractor = new SabrExtractor(trackType, representation.format, sabrStream);

                val extractor: Extractor
                if (MimeTypes.APPLICATION_RAWCC == containerMimeType) {
                    extractor = RawCcExtractor(representation.format)
                } else if (mimeTypeIsWebm(containerMimeType!!)) {
                    extractor = SabrMatroskaAdapter(SabrMatroskaAdapter.FLAG_DISABLE_SEEK_FOR_CUES, sabrStream!!)
                } else {
                    var flags = 0
                    if (enableEventMessageTrack) {
                        flags = flags or FragmentedMp4Extractor.FLAG_ENABLE_EMSG_TRACK
                    }
                    extractor =
                        SabrFragmentedMp4Adapter(
                            flags, null, null, null, closedCaptionFormats, playerEmsgTrackOutput, sabrStream!!
                        )
                }

                // Prefer drmInitData obtained from the manifest over drmInitData obtained from the stream,
                // as per DASH IF Interoperability Recommendations V3.0, 7.5.3.
                return ChunkExtractorWrapper(extractor, trackType, representation.format)
            }
        }
    }
}

