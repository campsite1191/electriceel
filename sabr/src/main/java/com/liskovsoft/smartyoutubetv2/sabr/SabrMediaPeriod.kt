package com.liskovsoft.smartyoutubetv2.sabr

import android.util.Pair as AndroidPair
import android.util.SparseIntArray
import androidx.annotation.Nullable
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.LoadingInfo
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.drm.DrmSessionEventListener
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.source.CompositeSequenceableLoaderFactory
import androidx.media3.exoplayer.source.EmptySampleStream
import androidx.media3.exoplayer.source.MediaPeriod
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MediaSourceEventListener
import androidx.media3.exoplayer.source.MediaSourceEventListener.EventDispatcher
import androidx.media3.exoplayer.source.SampleStream
import androidx.media3.exoplayer.source.SequenceableLoader
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.source.chunk.ChunkSampleStream
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.Allocator
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoaderErrorThrower
import com.liskovsoft.smartyoutubetv2.sabr.PlayerEmsgHandler.PlayerEmsgCallback
import com.liskovsoft.smartyoutubetv2.sabr.PlayerEmsgHandler.PlayerTrackEmsgHandler
import com.liskovsoft.smartyoutubetv2.sabr.manifest.AdaptationSet
import com.liskovsoft.smartyoutubetv2.sabr.manifest.EventStream
import com.liskovsoft.smartyoutubetv2.sabr.manifest.Period
import com.liskovsoft.smartyoutubetv2.sabr.manifest.Representation
import com.liskovsoft.smartyoutubetv2.sabr.manifest.SabrManifest
import java.io.IOException
import java.util.IdentityHashMap

internal class SabrMediaPeriod(
    val id: Int,
    manifest: SabrManifest,
    periodIndex: Int,
    private val chunkSourceFactory: SabrChunkSource.Factory,
    @Nullable private val transferListener: TransferListener?,
    private val loadErrorHandlingPolicy: LoadErrorHandlingPolicy,
    private val eventDispatcher: EventDispatcher,
    private val elapsedRealtimeOffsetMs: Long,
    private val manifestLoaderErrorThrower: LoaderErrorThrower,
    private val allocator: Allocator,
    private val compositeSequenceableLoaderFactory: CompositeSequenceableLoaderFactory,
    playerEmsgCallback: PlayerEmsgCallback
) : MediaPeriod,
    SequenceableLoader.Callback<ChunkSampleStream<SabrChunkSource>>,
    ChunkSampleStream.ReleaseCallback<SabrChunkSource> {
    private val drmEventDispatcher: DrmSessionEventListener.EventDispatcher
    private val trackGroups: TrackGroupArray
    private val trackGroupInfos: Array<TrackGroupInfo>
    private val playerEmsgHandler: PlayerEmsgHandler
    private val trackEmsgHandlerBySampleStream:
            IdentityHashMap<ChunkSampleStream<SabrChunkSource>, PlayerTrackEmsgHandler?>

    private var callback: MediaPeriod.Callback? = null
    private var sampleStreams: Array<ChunkSampleStream<SabrChunkSource>>
    private var compositeSequenceableLoader: SequenceableLoader
    private var eventSampleStreams: Array<EventSampleStream>
    private var manifest: SabrManifest
    private var periodIndex: Int
    private lateinit var eventStreams: List<EventStream>

    init {
        this.manifest = manifest
        this.periodIndex = periodIndex
        // SABR streams are not encrypted: no DRM session manager, dispatcher only tags SampleQueue events.
        drmEventDispatcher = DrmSessionEventListener.EventDispatcher()
            .withParameters(periodIndex, MediaSource.MediaPeriodId(Any()))
        playerEmsgHandler = PlayerEmsgHandler(manifest, playerEmsgCallback, allocator)
        sampleStreams = newSampleStreamArray(0)
        eventSampleStreams = emptyArray()
        trackEmsgHandlerBySampleStream = IdentityHashMap()
        compositeSequenceableLoader =
            compositeSequenceableLoaderFactory.createCompositeSequenceableLoader(*sampleStreams)
        val period = manifest.getPeriod(periodIndex)
        val result = buildTrackGroups(period.adaptationSets)
        trackGroups = result.first
        trackGroupInfos = result.second
    }

    override fun prepare(callback: MediaPeriod.Callback, positionUs: Long) {
        this.callback = callback
        callback.onPrepared(this)
    }

    @Throws(IOException::class)
    override fun maybeThrowPrepareError() {
        manifestLoaderErrorThrower.maybeThrowError()
    }

    override fun getTrackGroups(): TrackGroupArray {
        return trackGroups
    }

    override fun selectTracks(
        selections: Array<ExoTrackSelection?>,
        mayRetainStreamFlags: BooleanArray,
        streams: Array<SampleStream?>,
        streamResetFlags: BooleanArray,
        positionUs: Long
    ): Long {
        val streamIndexToTrackGroupIndex = getStreamIndexToTrackGroupIndex(selections)
        releaseDisabledStreams(selections, mayRetainStreamFlags, streams)
        releaseOrphanEmbeddedStreams(selections, streams, streamIndexToTrackGroupIndex)
        selectNewStreams(
            selections, streams, streamResetFlags, positionUs, streamIndexToTrackGroupIndex
        )

        val sampleStreamList = ArrayList<ChunkSampleStream<SabrChunkSource>>()
        val eventSampleStreamList = ArrayList<EventSampleStream>()
        for (sampleStream in streams) {
            if (sampleStream is ChunkSampleStream<*>) {
                @Suppress("UNCHECKED_CAST")
                val stream = sampleStream as ChunkSampleStream<SabrChunkSource>
                sampleStreamList.add(stream)
            } else if (sampleStream is EventSampleStream) {
                eventSampleStreamList.add(sampleStream)
            }
        }
        sampleStreams = sampleStreamList.toTypedArray()
        eventSampleStreams = eventSampleStreamList.toTypedArray()

        compositeSequenceableLoader =
            compositeSequenceableLoaderFactory.createCompositeSequenceableLoader(*sampleStreams)
        return positionUs
    }

    override fun discardBuffer(positionUs: Long, toKeyframe: Boolean) {
        for (sampleStream in sampleStreams) {
            sampleStream.discardBuffer(positionUs, toKeyframe)
        }
    }

    override fun readDiscontinuity(): Long {
        return C.TIME_UNSET
    }

    override fun seekToUs(positionUs: Long): Long {
        for (sampleStream in sampleStreams) {
            sampleStream.seekToUs(positionUs)
        }
        for (sampleStream in eventSampleStreams) {
            sampleStream.seekToUs(positionUs)
        }
        return positionUs
    }

    override fun getAdjustedSeekPositionUs(positionUs: Long, seekParameters: SeekParameters): Long {
        for (sampleStream in sampleStreams) {
            if (sampleStream.primaryTrackType == C.TRACK_TYPE_VIDEO) {
                return sampleStream.getAdjustedSeekPositionUs(positionUs, seekParameters)
            }
        }
        return positionUs
    }

    override fun getBufferedPositionUs(): Long {
        return compositeSequenceableLoader.bufferedPositionUs
    }

    override fun getNextLoadPositionUs(): Long {
        return compositeSequenceableLoader.nextLoadPositionUs
    }

    override fun continueLoading(loadingInfo: LoadingInfo): Boolean {
        return compositeSequenceableLoader.continueLoading(loadingInfo)
    }

    override fun isLoading(): Boolean {
        return compositeSequenceableLoader.isLoading
    }

    override fun reevaluateBuffer(positionUs: Long) {
        compositeSequenceableLoader.reevaluateBuffer(positionUs)
    }

    // SequenceableLoader.Callback implementation.
    override fun onContinueLoadingRequested(source: ChunkSampleStream<SabrChunkSource>) {
        callback!!.onContinueLoadingRequested(this)
    }

    @Synchronized
    override fun onSampleStreamReleased(stream: ChunkSampleStream<SabrChunkSource>) {
        val trackEmsgHandler = trackEmsgHandlerBySampleStream.remove(stream)
        trackEmsgHandler?.release()
    }

    /**
     * Updates the [SabrManifest] and the index of this period in the manifest.
     *
     * @param manifest The updated manifest.
     * @param periodIndex the new index of this period in the updated manifest.
     */
    fun updateManifest(manifest: SabrManifest, periodIndex: Int) {
        this.manifest = manifest
        this.periodIndex = periodIndex
        playerEmsgHandler.updateManifest(manifest)
        for (sampleStream in sampleStreams) {
            sampleStream.chunkSource.updateManifest(manifest, periodIndex)
        }
        callback!!.onContinueLoadingRequested(this)
    }

    fun release() {
        playerEmsgHandler.release()
        for (sampleStream in sampleStreams) {
            sampleStream.release(this)
        }
        callback = null
    }

    private fun buildTrackGroups(
        adaptationSets: List<AdaptationSet>
    ): AndroidPair<TrackGroupArray, Array<TrackGroupInfo>> {
        val groupedAdaptationSetIndices = getGroupedAdaptationSetIndices(adaptationSets)

        val primaryGroupCount = groupedAdaptationSetIndices.size
        val primaryGroupHasEventMessageTrackFlags = BooleanArray(primaryGroupCount)
        val primaryGroupCea608TrackFormats = arrayOfNulls<Array<Format>>(primaryGroupCount)
        val totalEmbeddedTrackGroupCount = identifyEmbeddedTracks(
            primaryGroupCount,
            adaptationSets,
            groupedAdaptationSetIndices,
            primaryGroupHasEventMessageTrackFlags,
            primaryGroupCea608TrackFormats
        )

        val totalGroupCount = primaryGroupCount + totalEmbeddedTrackGroupCount
        val trackGroups = arrayOfNulls<TrackGroup>(totalGroupCount)
        val trackGroupInfos = arrayOfNulls<TrackGroupInfo>(totalGroupCount)

        buildPrimaryAndEmbeddedTrackGroupInfos(
            adaptationSets,
            groupedAdaptationSetIndices,
            primaryGroupCount,
            primaryGroupHasEventMessageTrackFlags,
            primaryGroupCea608TrackFormats,
            trackGroups,
            trackGroupInfos
        )

        @Suppress("UNCHECKED_CAST")
        return AndroidPair.create(
            TrackGroupArray(*trackGroups.requireNoNulls()),
            trackGroupInfos as Array<TrackGroupInfo>
        )
    }

    private fun getGroupedAdaptationSetIndices(adaptationSets: List<AdaptationSet>): Array<IntArray> {
        val adaptationSetCount = adaptationSets.size
        val idToIndexMap = SparseIntArray(adaptationSetCount)
        for (i in 0 until adaptationSetCount) {
            idToIndexMap.put(adaptationSets[i].id, i)
        }

        val groupedAdaptationSetIndices = ArrayList<IntArray>(adaptationSetCount)
        val adaptationSetUsedFlags = BooleanArray(adaptationSetCount)

        for (i in 0 until adaptationSetCount) {
            if (adaptationSetUsedFlags[i]) {
                // This adaptation set has already been included in a group.
                continue
            }
            adaptationSetUsedFlags[i] = true
            groupedAdaptationSetIndices.add(intArrayOf(i))
        }

        return groupedAdaptationSetIndices.toTypedArray()
    }

    /**
     * Iterates through list of primary track groups and identifies embedded tracks.
     *
     * @param primaryGroupCount The number of primary track groups.
     * @param adaptationSets The list of [AdaptationSet] of the current DASH period.
     * @param groupedAdaptationSetIndices The indices of [AdaptationSet] that belongs to the
     * same primary group, grouped in primary track groups order.
     * @param primaryGroupHasEventMessageTrackFlags An output array to be filled with flags indicating
     * whether each of the primary track groups contains an embedded event message track.
     * @param primaryGroupCea608TrackFormats An output array to be filled with track formats for
     * CEA-608 tracks embedded in each of the primary track groups.
     * @return Total number of embedded track groups.
     */
    private fun identifyEmbeddedTracks(
        primaryGroupCount: Int,
        adaptationSets: List<AdaptationSet>,
        groupedAdaptationSetIndices: Array<IntArray>,
        primaryGroupHasEventMessageTrackFlags: BooleanArray,
        primaryGroupCea608TrackFormats: Array<Array<Format>?>
    ): Int {
        var numEmbeddedTrackGroups = 0
        for (i in 0 until primaryGroupCount) {
            primaryGroupCea608TrackFormats[i] =
                getCea608TrackFormats(adaptationSets, groupedAdaptationSetIndices[i])
            if (primaryGroupCea608TrackFormats[i]!!.isNotEmpty()) {
                numEmbeddedTrackGroups++
            }
        }
        return numEmbeddedTrackGroups
    }

    private fun buildPrimaryAndEmbeddedTrackGroupInfos(
        adaptationSets: List<AdaptationSet>,
        groupedAdaptationSetIndices: Array<IntArray>,
        primaryGroupCount: Int,
        primaryGroupHasEventMessageTrackFlags: BooleanArray,
        primaryGroupCea608TrackFormats: Array<Array<Format>?>,
        trackGroups: Array<TrackGroup?>,
        trackGroupInfos: Array<TrackGroupInfo?>
    ): Int {
        var trackGroupCount = 0
        for (i in 0 until primaryGroupCount) {
            val adaptationSetIndices = groupedAdaptationSetIndices[i]
            val representations = ArrayList<Representation>()
            for (adaptationSetIndex in adaptationSetIndices) {
                representations.addAll(adaptationSets[adaptationSetIndex].representations)
            }
            val formats = Array(representations.size) { representations[it].format }

            val firstAdaptationSet = adaptationSets[adaptationSetIndices[0]]
            val primaryTrackGroupIndex = trackGroupCount++
            val eventMessageTrackGroupIndex =
                if (primaryGroupHasEventMessageTrackFlags[i]) trackGroupCount++ else C.INDEX_UNSET
            val cea608TrackGroupIndex =
                if (primaryGroupCea608TrackFormats[i]!!.isNotEmpty()) trackGroupCount++ else C.INDEX_UNSET

            @Suppress("UNCHECKED_CAST")
            trackGroups[primaryTrackGroupIndex] = TrackGroup(*formats)
            trackGroupInfos[primaryTrackGroupIndex] = TrackGroupInfo.primaryTrack(
                firstAdaptationSet.type,
                adaptationSetIndices,
                primaryTrackGroupIndex,
                eventMessageTrackGroupIndex,
                cea608TrackGroupIndex
            )
            if (eventMessageTrackGroupIndex != C.INDEX_UNSET) {
                val format = Format.Builder()
                    .setId(firstAdaptationSet.id.toString() + ":emsg")
                    .setSampleMimeType(MimeTypes.APPLICATION_EMSG)
                    .build()
                trackGroups[eventMessageTrackGroupIndex] = TrackGroup(format)
                trackGroupInfos[eventMessageTrackGroupIndex] =
                    TrackGroupInfo.embeddedEmsgTrack(adaptationSetIndices, primaryTrackGroupIndex)
            }
            if (cea608TrackGroupIndex != C.INDEX_UNSET) {
                trackGroups[cea608TrackGroupIndex] = TrackGroup(*primaryGroupCea608TrackFormats[i]!!)
                trackGroupInfos[cea608TrackGroupIndex] =
                    TrackGroupInfo.embeddedCea608Track(adaptationSetIndices, primaryTrackGroupIndex)
            }
        }
        return trackGroupCount
    }

    private fun getCea608TrackFormats(
        adaptationSets: List<AdaptationSet>, adaptationSetIndices: IntArray
    ): Array<Format> {
        return emptyArray()
    }

    private fun getStreamIndexToTrackGroupIndex(selections: Array<ExoTrackSelection?>): IntArray {
        val streamIndexToTrackGroupIndex = IntArray(selections.size)
        for (i in selections.indices) {
            streamIndexToTrackGroupIndex[i] = if (selections[i] != null) {
                trackGroups.indexOf(selections[i]!!.trackGroup)
            } else {
                C.INDEX_UNSET
            }
        }
        return streamIndexToTrackGroupIndex
    }

    private fun releaseDisabledStreams(
        selections: Array<ExoTrackSelection?>,
        mayRetainStreamFlags: BooleanArray,
        streams: Array<SampleStream?>
    ) {
        for (i in selections.indices) {
            if (selections[i] == null || !mayRetainStreamFlags[i]) {
                if (streams[i] is ChunkSampleStream<*>) {
                    @Suppress("UNCHECKED_CAST")
                    val stream = streams[i] as ChunkSampleStream<SabrChunkSource>
                    stream.release(this)
                } else if (streams[i] is ChunkSampleStream<*>.EmbeddedSampleStream) {
                    (streams[i] as ChunkSampleStream<*>.EmbeddedSampleStream).release()
                }
                streams[i] = null
            }
        }
    }

    private fun releaseOrphanEmbeddedStreams(
        selections: Array<ExoTrackSelection?>,
        streams: Array<SampleStream?>,
        streamIndexToTrackGroupIndex: IntArray
    ) {
        for (i in selections.indices) {
            if (streams[i] is EmptySampleStream || streams[i] is ChunkSampleStream<*>.EmbeddedSampleStream) {
                // We need to release an embedded stream if the corresponding primary stream is released.
                val primaryStreamIndex = getPrimaryStreamIndex(i, streamIndexToTrackGroupIndex)
                val mayRetainStream: Boolean
                if (primaryStreamIndex == C.INDEX_UNSET) {
                    // If the corresponding primary stream is not selected, we may retain an existing
                    // EmptySampleStream.
                    mayRetainStream = streams[i] is EmptySampleStream
                } else {
                    // If the corresponding primary stream is selected, we may retain the embedded stream if
                    // the stream's parent still matches.
                    mayRetainStream = streams[i] is ChunkSampleStream<*>.EmbeddedSampleStream &&
                            (streams[i] as ChunkSampleStream<*>.EmbeddedSampleStream).parent == streams[primaryStreamIndex]
                }
                if (!mayRetainStream) {
                    if (streams[i] is ChunkSampleStream<*>.EmbeddedSampleStream) {
                        (streams[i] as ChunkSampleStream<*>.EmbeddedSampleStream).release()
                    }
                    streams[i] = null
                }
            }
        }
    }

    private fun getPrimaryStreamIndex(
        embeddedStreamIndex: Int,
        streamIndexToTrackGroupIndex: IntArray
    ): Int {
        val embeddedTrackGroupIndex = streamIndexToTrackGroupIndex[embeddedStreamIndex]
        if (embeddedTrackGroupIndex == C.INDEX_UNSET) {
            return C.INDEX_UNSET
        }
        val primaryTrackGroupIndex = trackGroupInfos[embeddedTrackGroupIndex].primaryTrackGroupIndex
        for (i in streamIndexToTrackGroupIndex.indices) {
            val trackGroupIndex = streamIndexToTrackGroupIndex[i]
            if (trackGroupIndex == primaryTrackGroupIndex &&
                trackGroupInfos[trackGroupIndex].trackGroupCategory == TrackGroupInfo.CATEGORY_PRIMARY
            ) {
                return i
            }
        }
        return C.INDEX_UNSET
    }

    private fun selectNewStreams(
        selections: Array<ExoTrackSelection?>,
        streams: Array<SampleStream?>,
        streamResetFlags: BooleanArray,
        positionUs: Long,
        streamIndexToTrackGroupIndex: IntArray
    ) {
        // Create newly selected primary and event streams.
        for (i in selections.indices) {
            val selection = selections[i] ?: continue
            if (streams[i] == null) {
                // Create new stream for selection.
                streamResetFlags[i] = true
                val trackGroupIndex = streamIndexToTrackGroupIndex[i]
                val trackGroupInfo = trackGroupInfos[trackGroupIndex]
                if (trackGroupInfo.trackGroupCategory == TrackGroupInfo.CATEGORY_PRIMARY) {
                    streams[i] = buildSampleStream(trackGroupInfo, selection, positionUs)
                } else if (trackGroupInfo.trackGroupCategory == TrackGroupInfo.CATEGORY_MANIFEST_EVENTS) {
                    val eventStream = eventStreams[trackGroupInfo.eventStreamGroupIndex]
                    val format = selection.trackGroup.getFormat(0)
                    streams[i] = EventSampleStream(format, eventStream, manifest.dynamic)
                }
            } else if (streams[i] is ChunkSampleStream<*>) {
                // Update selection in existing stream.
                @Suppress("UNCHECKED_CAST")
                val stream = streams[i] as ChunkSampleStream<SabrChunkSource>
                stream.chunkSource.updateTrackSelection(selection)
            }
        }
        // Create newly selected embedded streams from the corresponding primary stream. Note that this
        // second pass is needed because the primary stream may not have been created yet in a first
        // pass if the index of the primary stream is greater than the index of the embedded stream.
        for (i in selections.indices) {
            if (streams[i] == null && selections[i] != null) {
                val trackGroupIndex = streamIndexToTrackGroupIndex[i]
                val trackGroupInfo = trackGroupInfos[trackGroupIndex]
                if (trackGroupInfo.trackGroupCategory == TrackGroupInfo.CATEGORY_EMBEDDED) {
                    val primaryStreamIndex = getPrimaryStreamIndex(i, streamIndexToTrackGroupIndex)
                    if (primaryStreamIndex == C.INDEX_UNSET) {
                        // If an embedded track is selected without the corresponding primary track, create an
                        // empty sample stream instead.
                        streams[i] = EmptySampleStream()
                    } else {
                        streams[i] = (streams[primaryStreamIndex] as ChunkSampleStream<*>)
                            .selectEmbeddedTrack(positionUs, trackGroupInfo.trackType)
                    }
                }
            }
        }
    }

    private fun buildSampleStream(
        trackGroupInfo: TrackGroupInfo,
        selection: ExoTrackSelection,
        positionUs: Long
    ): ChunkSampleStream<SabrChunkSource> {
        var embeddedTrackCount = 0
        val enableEventMessageTrack =
            trackGroupInfo.embeddedEventMessageTrackGroupIndex != C.INDEX_UNSET
        val embeddedEventMessageTrackGroup: TrackGroup?
        if (enableEventMessageTrack) {
            embeddedEventMessageTrackGroup =
                trackGroups.get(trackGroupInfo.embeddedEventMessageTrackGroupIndex)
            embeddedTrackCount++
        } else {
            embeddedEventMessageTrackGroup = null
        }
        val enableCea608Tracks = trackGroupInfo.embeddedCea608TrackGroupIndex != C.INDEX_UNSET
        val embeddedCea608TrackGroup: TrackGroup?
        if (enableCea608Tracks) {
            embeddedCea608TrackGroup =
                trackGroups.get(trackGroupInfo.embeddedCea608TrackGroupIndex)
            embeddedTrackCount += embeddedCea608TrackGroup.length
        } else {
            embeddedCea608TrackGroup = null
        }

        val embeddedTrackFormats = arrayOfNulls<Format>(embeddedTrackCount)
        val embeddedTrackTypes = IntArray(embeddedTrackCount)
        embeddedTrackCount = 0
        if (enableEventMessageTrack) {
            embeddedTrackFormats[embeddedTrackCount] = embeddedEventMessageTrackGroup!!.getFormat(0)
            embeddedTrackTypes[embeddedTrackCount] = C.TRACK_TYPE_METADATA
            embeddedTrackCount++
        }
        val embeddedCea608TrackFormats = ArrayList<Format>()
        if (enableCea608Tracks) {
            for (i in 0 until embeddedCea608TrackGroup!!.length) {
                embeddedTrackFormats[embeddedTrackCount] = embeddedCea608TrackGroup.getFormat(i)
                embeddedTrackTypes[embeddedTrackCount] = C.TRACK_TYPE_TEXT
                embeddedCea608TrackFormats.add(embeddedTrackFormats[embeddedTrackCount]!!)
                embeddedTrackCount++
            }
        }

        val trackPlayerEmsgHandler =
            if (manifest.dynamic && enableEventMessageTrack) playerEmsgHandler.newPlayerTrackEmsgHandler() else null
        val chunkSource = chunkSourceFactory.createSabrChunkSource(
            manifestLoaderErrorThrower,
            manifest,
            periodIndex,
            trackGroupInfo.adaptationSetIndices,
            selection,
            trackGroupInfo.trackType,
            elapsedRealtimeOffsetMs,
            enableEventMessageTrack,
            embeddedCea608TrackFormats,
            trackPlayerEmsgHandler,
            transferListener
        )
        val stream = ChunkSampleStream(
            trackGroupInfo.trackType,
            embeddedTrackTypes,
            embeddedTrackFormats.requireNoNulls(),
            chunkSource,
            this,
            allocator,
            positionUs,
            // No DRM on SABR: Media3's ChunkSampleStream requires a manager (its sample queue checks it non-null)
            DrmSessionManager.DRM_UNSUPPORTED,
            drmEventDispatcher,
            loadErrorHandlingPolicy,
            eventDispatcher,
            false,
            positionUs,
            null
        )
        synchronized(this) {
            // The map is also accessed on the loading thread so synchronize access.
            trackEmsgHandlerBySampleStream.put(stream, trackPlayerEmsgHandler)
        }
        return stream
    }

    private class TrackGroupInfo private constructor(
        val trackType: Int,
        val trackGroupCategory: Int,
        val adaptationSetIndices: IntArray,
        val primaryTrackGroupIndex: Int,
        val embeddedEventMessageTrackGroupIndex: Int,
        val embeddedCea608TrackGroupIndex: Int,
        val eventStreamGroupIndex: Int
    ) {
        companion object {
            /**
             * A normal track group that has its samples drawn from the stream.
             * For example: a video Track Group or an audio Track Group.
             */
            const val CATEGORY_PRIMARY = 0

            /**
             * A track group whose samples are embedded within one of the primary streams. For example: an
             * EMSG track has its sample embedded in emsg atoms in one of the primary streams.
             */
            const val CATEGORY_EMBEDDED = 1

            /**
             * A track group that has its samples listed explicitly in the DASH manifest file.
             * For example: an EventStream track has its sample (Events) included directly in the DASH
             * manifest file.
             */
            const val CATEGORY_MANIFEST_EVENTS = 2

            fun primaryTrack(
                trackType: Int,
                adaptationSetIndices: IntArray,
                primaryTrackGroupIndex: Int,
                embeddedEventMessageTrackGroupIndex: Int,
                embeddedCea608TrackGroupIndex: Int
            ): TrackGroupInfo {
                return TrackGroupInfo(
                    trackType,
                    CATEGORY_PRIMARY,
                    adaptationSetIndices,
                    primaryTrackGroupIndex,
                    embeddedEventMessageTrackGroupIndex,
                    embeddedCea608TrackGroupIndex,
                    /* eventStreamGroupIndex= */ -1
                )
            }

            fun embeddedEmsgTrack(
                adaptationSetIndices: IntArray,
                primaryTrackGroupIndex: Int
            ): TrackGroupInfo {
                return TrackGroupInfo(
                    C.TRACK_TYPE_METADATA,
                    CATEGORY_EMBEDDED,
                    adaptationSetIndices,
                    primaryTrackGroupIndex,
                    C.INDEX_UNSET,
                    C.INDEX_UNSET,
                    /* eventStreamGroupIndex= */ -1
                )
            }

            fun embeddedCea608Track(
                adaptationSetIndices: IntArray,
                primaryTrackGroupIndex: Int
            ): TrackGroupInfo {
                return TrackGroupInfo(
                    C.TRACK_TYPE_TEXT,
                    CATEGORY_EMBEDDED,
                    adaptationSetIndices,
                    primaryTrackGroupIndex,
                    C.INDEX_UNSET,
                    C.INDEX_UNSET,
                    /* eventStreamGroupIndex= */ -1
                )
            }

            fun mpdEventTrack(eventStreamIndex: Int): TrackGroupInfo {
                return TrackGroupInfo(
                    C.TRACK_TYPE_METADATA,
                    CATEGORY_MANIFEST_EVENTS,
                    IntArray(0),
                    /* primaryTrackGroupIndex= */ -1,
                    C.INDEX_UNSET,
                    C.INDEX_UNSET,
                    eventStreamIndex
                )
            }
        }
    }

    companion object {
        @Suppress("UNCHECKED_CAST")
        private fun newSampleStreamArray(length: Int): Array<ChunkSampleStream<SabrChunkSource>> {
            return arrayOfNulls<ChunkSampleStream<SabrChunkSource>>(length) as Array<ChunkSampleStream<SabrChunkSource>>
        }
    }
}
