package com.liskovsoft.smartyoutubetv2.sabr

import android.util.SparseIntArray
import androidx.annotation.Nullable
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackGroup
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.LoadingInfo
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.drm.DrmSessionEventListener
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.source.CompositeSequenceableLoaderFactory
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
import com.liskovsoft.smartyoutubetv2.sabr.manifest.AdaptationSet
import com.liskovsoft.smartyoutubetv2.sabr.manifest.Representation
import com.liskovsoft.smartyoutubetv2.sabr.manifest.SabrManifest
import java.io.IOException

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
    private val compositeSequenceableLoaderFactory: CompositeSequenceableLoaderFactory
) : MediaPeriod,
    SequenceableLoader.Callback<ChunkSampleStream<SabrChunkSource>>,
    ChunkSampleStream.ReleaseCallback<SabrChunkSource> {
    private val drmEventDispatcher: DrmSessionEventListener.EventDispatcher
    private val trackGroups: TrackGroupArray
    private val trackGroupInfos: Array<TrackGroupInfo>
    private var callback: MediaPeriod.Callback? = null
    private var sampleStreams: Array<ChunkSampleStream<SabrChunkSource>>
    private var compositeSequenceableLoader: SequenceableLoader
    private var manifest: SabrManifest
    private var periodIndex: Int

    init {
        this.manifest = manifest
        this.periodIndex = periodIndex
        // SABR streams are not encrypted: no DRM session manager, dispatcher only tags SampleQueue events.
        drmEventDispatcher = DrmSessionEventListener.EventDispatcher()
            .withParameters(periodIndex, MediaSource.MediaPeriodId(Any()))
        sampleStreams = newSampleStreamArray(0)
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
        selectNewStreams(
            selections, streams, streamResetFlags, positionUs, streamIndexToTrackGroupIndex
        )

        val sampleStreamList = ArrayList<ChunkSampleStream<SabrChunkSource>>()
        for (sampleStream in streams) {
            if (sampleStream is ChunkSampleStream<*>) {
                @Suppress("UNCHECKED_CAST")
                val stream = sampleStream as ChunkSampleStream<SabrChunkSource>
                sampleStreamList.add(stream)
            }
        }
        sampleStreams = sampleStreamList.toTypedArray()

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

    override fun onSampleStreamReleased(stream: ChunkSampleStream<SabrChunkSource>) {
        // Nothing per-stream to release.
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
        for (sampleStream in sampleStreams) {
            sampleStream.chunkSource.updateManifest(manifest, periodIndex)
        }
        callback!!.onContinueLoadingRequested(this)
    }

    fun release() {
        for (sampleStream in sampleStreams) {
            sampleStream.release(this)
        }
        callback = null
    }

    private fun buildTrackGroups(
        adaptationSets: List<AdaptationSet>
    ): Pair<TrackGroupArray, Array<TrackGroupInfo>> {
        val groupedAdaptationSetIndices = getGroupedAdaptationSetIndices(adaptationSets)

        val trackGroups = Array(groupedAdaptationSetIndices.size) { groupIndex ->
            val formats = groupedAdaptationSetIndices[groupIndex]
                .flatMap { adaptationSets[it].representations }
                .map { it.format }
            TrackGroup(*formats.toTypedArray())
        }
        val trackGroupInfos = Array(groupedAdaptationSetIndices.size) { groupIndex ->
            TrackGroupInfo(
                adaptationSets[groupedAdaptationSetIndices[groupIndex][0]].type,
                groupedAdaptationSetIndices[groupIndex]
            )
        }

        return Pair(TrackGroupArray(*trackGroups), trackGroupInfos)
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
                }
                streams[i] = null
            }
        }
    }

    private fun selectNewStreams(
        selections: Array<ExoTrackSelection?>,
        streams: Array<SampleStream?>,
        streamResetFlags: BooleanArray,
        positionUs: Long,
        streamIndexToTrackGroupIndex: IntArray
    ) {
        for (i in selections.indices) {
            val selection = selections[i] ?: continue
            if (streams[i] == null) {
                streamResetFlags[i] = true
                val trackGroupInfo = trackGroupInfos[streamIndexToTrackGroupIndex[i]]
                streams[i] = buildSampleStream(trackGroupInfo, selection, positionUs)
            } else if (streams[i] is ChunkSampleStream<*>) {
                @Suppress("UNCHECKED_CAST")
                val stream = streams[i] as ChunkSampleStream<SabrChunkSource>
                stream.chunkSource.updateTrackSelection(selection)
            }
        }
    }

    private fun buildSampleStream(
        trackGroupInfo: TrackGroupInfo,
        selection: ExoTrackSelection,
        positionUs: Long
    ): ChunkSampleStream<SabrChunkSource> {
        val chunkSource = chunkSourceFactory.createSabrChunkSource(
            manifestLoaderErrorThrower,
            manifest,
            periodIndex,
            trackGroupInfo.adaptationSetIndices,
            selection,
            trackGroupInfo.trackType,
            elapsedRealtimeOffsetMs,
            transferListener
        )
        return ChunkSampleStream(
            trackGroupInfo.trackType,
            IntArray(0),
            emptyArray<Format>(),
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
    }

    private class TrackGroupInfo(
        val trackType: Int,
        val adaptationSetIndices: IntArray
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        private fun newSampleStreamArray(length: Int): Array<ChunkSampleStream<SabrChunkSource>> {
            return arrayOfNulls<ChunkSampleStream<SabrChunkSource>>(length) as Array<ChunkSampleStream<SabrChunkSource>>
        }
    }
}
