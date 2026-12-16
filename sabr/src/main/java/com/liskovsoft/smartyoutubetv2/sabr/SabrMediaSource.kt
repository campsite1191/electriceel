package com.liskovsoft.smartyoutubetv2.sabr

import android.net.Uri
import android.os.Handler
import android.os.SystemClock
import android.util.SparseArray
import androidx.annotation.Nullable
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Timeline
import androidx.media3.common.util.Assertions
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.BaseMediaSource
import androidx.media3.exoplayer.source.CompositeSequenceableLoaderFactory
import androidx.media3.exoplayer.source.DefaultCompositeSequenceableLoaderFactory
import androidx.media3.exoplayer.source.MediaPeriod
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MediaSourceEventListener
import androidx.media3.exoplayer.source.MediaSourceEventListener.EventDispatcher
import androidx.media3.exoplayer.upstream.Allocator
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.Loader
import androidx.media3.exoplayer.upstream.LoaderErrorThrower
import com.liskovsoft.smartyoutubetv2.sabr.PlayerEmsgHandler.PlayerEmsgCallback
import com.liskovsoft.smartyoutubetv2.sabr.manifest.AdaptationSet
import com.liskovsoft.smartyoutubetv2.sabr.manifest.SabrManifest
import java.io.IOException

class SabrMediaSource private constructor(
    private val manifest: SabrManifest,
    private val chunkSourceFactory: SabrChunkSource.Factory,
    private val compositeSequenceableLoaderFactory: CompositeSequenceableLoaderFactory,
    private val loadErrorHandlingPolicy: LoadErrorHandlingPolicy,
    private val livePresentationDelayMs: Long,
    private val livePresentationDelayOverridesManifest: Boolean,
    private val tag: Any?
) : BaseMediaSource() {
    private val mediaItem: MediaItem = MediaItem.EMPTY
    private var mediaTransferListener: TransferListener? = null
    private val manifestLoadErrorThrower: LoaderErrorThrower = ManifestLoadErrorThrower()
    private val playerEmsgCallback: PlayerEmsgCallback = DefaultPlayerEmsgCallback()
    private var loader: Loader? = null
    private var manifestFatalError: IOException? = null
    private val periodsById = SparseArray<SabrMediaPeriod>()
    private var elapsedRealtimeOffsetMs: Long = 0
    private var firstPeriodId: Int = 0

    /**
     * What it plays, e.g. for its streams to be fetched again (see SabrManifestBuilder#refresh)
     */
    fun getManifest(): SabrManifest {
        return manifest
    }

    override fun getMediaItem(): MediaItem {
        return mediaItem
    }

    override fun prepareSourceInternal(mediaTransferListener: TransferListener?) {
        this.mediaTransferListener = mediaTransferListener
        loader = Loader("Loader:SabrMediaSource")
        processManifest()
    }

    override fun releaseSourceInternal() {
        loader?.release()
        loader = null
        elapsedRealtimeOffsetMs = 0
        manifestFatalError = null
        firstPeriodId = 0
        periodsById.clear()
    }

    @Throws(IOException::class)
    override fun maybeThrowSourceInfoRefreshError() {
        manifestLoadErrorThrower.maybeThrowError()
    }

    override fun createPeriod(
        periodId: MediaSource.MediaPeriodId,
        allocator: Allocator,
        startPositionUs: Long
    ): MediaPeriod {
        val periodIndex = (periodId.periodUid as Int) - firstPeriodId
        val periodEventDispatcher = createEventDispatcher(periodId, manifest.getPeriod(periodIndex).startMs)
        val mediaPeriod = SabrMediaPeriod(
            firstPeriodId + periodIndex,
            manifest,
            periodIndex,
            chunkSourceFactory,
            mediaTransferListener,
            loadErrorHandlingPolicy,
            periodEventDispatcher,
            elapsedRealtimeOffsetMs,
            manifestLoadErrorThrower,
            allocator,
            compositeSequenceableLoaderFactory,
            playerEmsgCallback
        )
        periodsById.put(mediaPeriod.id, mediaPeriod)
        return mediaPeriod
    }

    override fun releasePeriod(mediaPeriod: MediaPeriod) {
        val sabrMediaPeriod = mediaPeriod as SabrMediaPeriod
        sabrMediaPeriod.release()
        periodsById.remove(sabrMediaPeriod.id)
    }

    private fun processManifest() {
        // Update any periods.
        for (i in 0 until periodsById.size()) {
            val id = periodsById.keyAt(i)
            if (id >= firstPeriodId) {
                periodsById.valueAt(i).updateManifest(manifest, id - firstPeriodId)
            } else {
                // This period has been removed from the manifest so it doesn't need to be updated.
            }
        }
        // Update the window.
        var windowChangingImplicitly = false
        val lastPeriodIndex = manifest.getPeriodCount() - 1
        val firstPeriodSeekInfo = PeriodSeekInfo.createPeriodSeekInfo(
            manifest.getPeriod(0),
            manifest.getPeriodDurationUs(0)
        )
        val lastPeriodSeekInfo = PeriodSeekInfo.createPeriodSeekInfo(
            manifest.getPeriod(lastPeriodIndex), manifest.getPeriodDurationUs(lastPeriodIndex)
        )
        // Get the period-relative start/end times.
        var currentStartTimeUs = firstPeriodSeekInfo.availableStartTimeUs
        var currentEndTimeUs = lastPeriodSeekInfo.availableEndTimeUs
        if (manifest.dynamic && !lastPeriodSeekInfo.isIndexExplicit) {
            // The manifest describes an incomplete live stream. Update the start/end times to reflect the
            // live stream duration and the manifest's time shift buffer depth.
            val liveStreamDurationUs = getNowUnixTimeUs() - C.msToUs(manifest.availabilityStartTimeMs)
            val liveStreamEndPositionInLastPeriodUs =
                liveStreamDurationUs - C.msToUs(manifest.getPeriod(lastPeriodIndex).startMs)
            currentEndTimeUs = Math.min(liveStreamEndPositionInLastPeriodUs, currentEndTimeUs)
            if (manifest.timeShiftBufferDepthMs != C.TIME_UNSET) {
                val timeShiftBufferDepthUs = C.msToUs(manifest.timeShiftBufferDepthMs)
                var offsetInPeriodUs = currentEndTimeUs - timeShiftBufferDepthUs
                var periodIndex = lastPeriodIndex
                while (offsetInPeriodUs < 0 && periodIndex > 0) {
                    offsetInPeriodUs += manifest.getPeriodDurationUs(--periodIndex)
                }
                if (periodIndex == 0) {
                    currentStartTimeUs = Math.max(currentStartTimeUs, offsetInPeriodUs)
                } else {
                    // The time shift buffer starts after the earliest period.
                    // TODO: Does this ever happen?
                    currentStartTimeUs = manifest.getPeriodDurationUs(0)
                }
            }
            windowChangingImplicitly = true
        }
        var windowDurationUs = currentEndTimeUs - currentStartTimeUs
        for (i in 0 until manifest.getPeriodCount() - 1) {
            windowDurationUs += manifest.getPeriodDurationUs(i)
        }
        var windowDefaultStartPositionUs = 0L
        if (manifest.dynamic) {
            var presentationDelayForManifestMs = livePresentationDelayMs
            if (!livePresentationDelayOverridesManifest &&
                manifest.suggestedPresentationDelayMs != C.TIME_UNSET
            ) {
                presentationDelayForManifestMs = manifest.suggestedPresentationDelayMs
            }
            // Snap the default position to the start of the segment containing it.
            windowDefaultStartPositionUs = windowDurationUs - C.msToUs(presentationDelayForManifestMs)
            if (windowDefaultStartPositionUs < MIN_LIVE_DEFAULT_START_POSITION_US) {
                // The default start position is too close to the start of the live window. Set it to the
                // minimum default start position provided the window is at least twice as big. Else set
                // it to the middle of the window.
                windowDefaultStartPositionUs = Math.min(
                    MIN_LIVE_DEFAULT_START_POSITION_US,
                    windowDurationUs / 2
                )
            }
        }
        val windowStartTimeMs = manifest.availabilityStartTimeMs +
                manifest.getPeriod(0).startMs + C.usToMs(currentStartTimeUs)
        val timeline = SabrTimeline(
            manifest.availabilityStartTimeMs,
            windowStartTimeMs,
            firstPeriodId,
            currentStartTimeUs,
            windowDurationUs,
            windowDefaultStartPositionUs,
            manifest,
            tag
        )
        refreshSourceInfo(timeline)
    }

    private fun getNowUnixTimeUs(): Long {
        return if (elapsedRealtimeOffsetMs != 0L) {
            C.msToUs(SystemClock.elapsedRealtime() + elapsedRealtimeOffsetMs)
        } else {
            C.msToUs(System.currentTimeMillis())
        }
    }

    class Factory(
        private val chunkSourceFactory: SabrChunkSource.Factory,
        @Nullable private val manifestDataSourceFactory: DataSource.Factory?
    ) : MediaSource.Factory {
        private var loadErrorHandlingPolicy: LoadErrorHandlingPolicy = DefaultLoadErrorHandlingPolicy()
        private val compositeSequenceableLoaderFactory: DefaultCompositeSequenceableLoaderFactory =
            DefaultCompositeSequenceableLoaderFactory()
        private var livePresentationDelayMs: Long = DEFAULT_LIVE_PRESENTATION_DELAY_MS
        private var livePresentationDelayOverridesManifest: Boolean = false
        private var isCreateCalled: Boolean = false
        private var tag: Any? = null

        override fun setDrmSessionManagerProvider(drmSessionManagerProvider: DrmSessionManagerProvider): Factory {
            // SABR streams are not encrypted: no DRM session manager is passed to periods.
            return this
        }

        override fun createMediaSource(mediaItem: MediaItem): SabrMediaSource {
            // SABR sources are created from sideloaded manifests (see createMediaSource(SabrManifest)):
            // a MediaItem carries one only as its tag.
            val tag = mediaItem.localConfiguration?.tag

            if (tag is SabrManifest) {
                return createMediaSource(tag)
            }

            throw IllegalStateException(
                "SabrMediaSource needs a sideloaded SabrManifest (in the MediaItem tag)"
            )
        }

        /**
         * Returns a new [SabrMediaSource] using the current parameters and the specified
         * sideloaded manifest.
         *
         * @param manifest The manifest.
         * @return The new [SabrMediaSource].
         */
        fun createMediaSource(manifest: SabrManifest): SabrMediaSource {
            isCreateCalled = true
            return SabrMediaSource(
                manifest,
                chunkSourceFactory,
                compositeSequenceableLoaderFactory,
                loadErrorHandlingPolicy,
                livePresentationDelayMs,
                livePresentationDelayOverridesManifest,
                tag
            )
        }

        /**
         * @deprecated Use [createMediaSource] and [addEventListener] instead.
         */
        @Deprecated("Use createMediaSource(SabrManifest) and addEventListener(Handler, MediaSourceEventListener) instead")
        fun createMediaSource(
            manifest: SabrManifest,
            eventHandler: Handler?,
            eventListener: MediaSourceEventListener?
        ): SabrMediaSource {
            isCreateCalled = true
            val mediaSource = createMediaSource(manifest)
            if (eventHandler != null && eventListener != null) {
                mediaSource.addEventListener(eventHandler, eventListener)
            }
            return mediaSource
        }

        override fun getSupportedTypes(): IntArray {
            return IntArray(0)
        }

        /**
         * Sets the [LoadErrorHandlingPolicy]. The default value is created by calling
         * [DefaultLoadErrorHandlingPolicy].
         *
         * Calling this method overrides any calls to [setMinLoadableRetryCount].
         *
         * @param loadErrorHandlingPolicy A [LoadErrorHandlingPolicy].
         * @return This factory, for convenience.
         * @throws IllegalStateException If one of the `create` methods has already been called.
         */
        override fun setLoadErrorHandlingPolicy(loadErrorHandlingPolicy: LoadErrorHandlingPolicy): Factory {
            Assertions.checkState(!isCreateCalled)
            this.loadErrorHandlingPolicy = loadErrorHandlingPolicy
            return this
        }

        /**
         * Sets the minimum number of times to retry if a loading error occurs. See [setLoadErrorHandlingPolicy] for the default value.
         *
         * Calling this method is equivalent to calling [setLoadErrorHandlingPolicy] with
         * [DefaultLoadErrorHandlingPolicy]
         *
         * @param minLoadableRetryCount The minimum number of times to retry if a loading error occurs.
         * @return This factory, for convenience.
         * @throws IllegalStateException If one of the `create` methods has already been called.
         * @deprecated Use [setLoadErrorHandlingPolicy] instead.
         */
        @Deprecated("Use setLoadErrorHandlingPolicy(LoadErrorHandlingPolicy) instead")
        fun setMinLoadableRetryCount(minLoadableRetryCount: Int): Factory {
            return setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(minLoadableRetryCount))
        }

        /**
         * Sets a tag for the media source which will be published in the [Timeline] of the
         * source as `Timeline#tag`.
         *
         * @param tag A tag for the media source.
         * @return This factory, for convenience.
         * @throws IllegalStateException If one of the `create` methods has already been called.
         */
        fun setTag(tag: Any?): Factory {
            Assertions.checkState(!isCreateCalled)
            this.tag = tag
            return this
        }

        /**
         * Sets the duration in milliseconds by which the default start position should precede the end
         * of the live window for live playbacks. The `overridesManifest` parameter specifies
         * whether the value is used in preference to one in the manifest, if present. The default value
         * is [DEFAULT_LIVE_PRESENTATION_DELAY_MS], and by default `overridesManifest` is
         * false.
         *
         * @param livePresentationDelayMs For live playbacks, the duration in milliseconds by which the
         * default start position should precede the end of the live window.
         * @param overridesManifest Whether the value is used in preference to one in the manifest, if
         * present.
         * @return This factory, for convenience.
         * @throws IllegalStateException If one of the `create` methods has already been called.
         */
        fun setLivePresentationDelayMs(livePresentationDelayMs: Long, overridesManifest: Boolean): Factory {
            Assertions.checkState(!isCreateCalled)
            this.livePresentationDelayMs = livePresentationDelayMs
            this.livePresentationDelayOverridesManifest = overridesManifest
            return this
        }
    }

    /**
     * A [LoaderErrorThrower] that throws fatal [IOException] that has occurred during
     * manifest loading from the manifest `loader`, or exception with the loaded manifest.
     */
    private inner class ManifestLoadErrorThrower : LoaderErrorThrower {
        @Throws(IOException::class)
        override fun maybeThrowError() {
            loader!!.maybeThrowError()
            maybeThrowManifestError()
        }

        @Throws(IOException::class)
        override fun maybeThrowError(minRetryCount: Int) {
            loader!!.maybeThrowError(minRetryCount)
            maybeThrowManifestError()
        }

        @Throws(IOException::class)
        private fun maybeThrowManifestError() {
            manifestFatalError?.let { throw it }
        }
    }

    private class DefaultPlayerEmsgCallback : PlayerEmsgCallback {
        override fun onDashManifestRefreshRequested() {
            //SabrMediaSource.this.onDashManifestRefreshRequested();
        }

        override fun onDashManifestPublishTimeExpired(expiredManifestPublishTimeUs: Long) {
            //SabrMediaSource.this.onDashManifestPublishTimeExpired(expiredManifestPublishTimeUs);
        }
    }

    private class SabrTimeline(
        private val presentationStartTimeMs: Long,
        private val windowStartTimeMs: Long,
        private val firstPeriodId: Int,
        private val offsetInFirstPeriodUs: Long,
        private val windowDurationUs: Long,
        private val windowDefaultStartPositionUs: Long,
        private val manifest: SabrManifest,
        private val windowTag: Any?
    ) : Timeline() {
        override fun getPeriodCount(): Int {
            return manifest.getPeriodCount()
        }

        override fun getPeriod(
            periodIndex: Int,
            period: Timeline.Period,
            setIdentifiers: Boolean
        ): Timeline.Period {
            Assertions.checkIndex(periodIndex, 0, getPeriodCount())
            val id: Any? = if (setIdentifiers) manifest.getPeriod(periodIndex).id else null
            val uid: Any? = if (setIdentifiers) firstPeriodId + periodIndex else null
            return period.set(
                id, uid, 0, manifest.getPeriodDurationUs(periodIndex),
                C.msToUs(manifest.getPeriod(periodIndex).startMs - manifest.getPeriod(0).startMs) - offsetInFirstPeriodUs
            )
        }

        override fun getWindowCount(): Int {
            return 1
        }

        override fun getWindow(
            windowIndex: Int,
            window: Timeline.Window,
            defaultPositionProjectionUs: Long
        ): Timeline.Window {
            Assertions.checkIndex(windowIndex, 0, 1)
            val windowDefaultStartPositionUs = getAdjustedWindowDefaultStartPositionUs(
                defaultPositionProjectionUs
            )
            val isDynamic = manifest.dynamic &&
                    manifest.minUpdatePeriodMs != C.TIME_UNSET &&
                    manifest.durationMs == C.TIME_UNSET
            val mediaItem = MediaItem.Builder().setTag(windowTag).build()
            val uid: Any = windowTag ?: manifest
            return window.set(
                uid,
                mediaItem,
                manifest,
                presentationStartTimeMs,
                windowStartTimeMs,
                0,
                /* isSeekable= */ true,
                isDynamic,
                null,
                windowDefaultStartPositionUs,
                windowDurationUs,
                /* firstPeriodIndex= */ 0,
                /* lastPeriodIndex= */ getPeriodCount() - 1,
                offsetInFirstPeriodUs
            )
        }

        override fun getIndexOfPeriod(uid: Any): Int {
            if (uid !is Int) {
                return C.INDEX_UNSET
            }
            val periodId = uid
            val periodIndex = periodId - firstPeriodId
            return if (periodIndex < 0 || periodIndex >= getPeriodCount()) C.INDEX_UNSET else periodIndex
        }

        private fun getAdjustedWindowDefaultStartPositionUs(defaultPositionProjectionUs: Long): Long {
            var windowDefaultStartPositionUs = this.windowDefaultStartPositionUs
            if (!manifest.dynamic) {
                return windowDefaultStartPositionUs
            }
            if (defaultPositionProjectionUs > 0) {
                windowDefaultStartPositionUs += defaultPositionProjectionUs
                if (windowDefaultStartPositionUs > windowDurationUs) {
                    // The projection takes us beyond the end of the live window.
                    return C.TIME_UNSET
                }
            }
            // Attempt to snap to the start of the corresponding video segment.
            var periodIndex = 0
            var defaultStartPositionInPeriodUs = offsetInFirstPeriodUs + windowDefaultStartPositionUs
            var periodDurationUs = manifest.getPeriodDurationUs(periodIndex)
            while (periodIndex < manifest.getPeriodCount() - 1 &&
                defaultStartPositionInPeriodUs >= periodDurationUs
            ) {
                defaultStartPositionInPeriodUs -= periodDurationUs
                periodIndex++
                periodDurationUs = manifest.getPeriodDurationUs(periodIndex)
            }
            val period = manifest.getPeriod(periodIndex)
            val videoAdaptationSetIndex = period.getAdaptationSetIndex(C.TRACK_TYPE_VIDEO)
            if (videoAdaptationSetIndex == C.INDEX_UNSET) {
                // No video adaptation set for snapping.
                return windowDefaultStartPositionUs
            }
            // If there are multiple video adaptation sets with unaligned segments, the initial time may
            // not correspond to the start of a segment in both, but this is an edge case.
            //SabrSegmentIndex snapIndex = period.adaptationSets.get(videoAdaptationSetIndex)
            //        .representations.get(0).getIndex();
            //if (snapIndex == null || snapIndex.getSegmentCount(periodDurationUs) == 0) {
            //    // Video adaptation set does not include a non-empty index for snapping.
            //    return windowDefaultStartPositionUs;
            //}
            //long segmentNum = snapIndex.getSegmentNum(defaultStartPositionInPeriodUs, periodDurationUs);
            //return windowDefaultStartPositionUs + snapIndex.getTimeUs(segmentNum)
            //        - defaultStartPositionInPeriodUs;

            val startTimeUs = 0L // TODO: calc SABR start time

            return windowDefaultStartPositionUs + startTimeUs - defaultStartPositionInPeriodUs
        }

        override fun getUidOfPeriod(periodIndex: Int): Any {
            Assertions.checkIndex(periodIndex, 0, getPeriodCount())
            return firstPeriodId + periodIndex
        }
    }

    private class PeriodSeekInfo private constructor(
        val isIndexExplicit: Boolean,
        val availableStartTimeUs: Long,
        val availableEndTimeUs: Long
    ) {
        companion object {
            fun createPeriodSeekInfo(period: com.liskovsoft.smartyoutubetv2.sabr.manifest.Period, durationUs: Long): PeriodSeekInfo {
                val adaptationSetCount = period.adaptationSets.size
                var availableStartTimeUs = 0L
                var availableEndTimeUs = Long.MAX_VALUE
                var isIndexExplicit = false
                var seenEmptyIndex = false

                var haveAudioVideoAdaptationSets = false
                for (i in 0 until adaptationSetCount) {
                    val type = period.adaptationSets[i].type
                    if (type == C.TRACK_TYPE_AUDIO || type == C.TRACK_TYPE_VIDEO) {
                        haveAudioVideoAdaptationSets = true
                        break
                    }
                }

                for (i in 0 until adaptationSetCount) {
                    val adaptationSet = period.adaptationSets[i]
                    // Exclude text adaptation sets from duration calculations, if we have at least one audio
                    // or video adaptation set. See: https://github.com/google/ExoPlayer/issues/4029
                    if (haveAudioVideoAdaptationSets && adaptationSet.type == C.TRACK_TYPE_TEXT) {
                        continue
                    }

                    // NOTE: In SABR the index always null because segments fetched dynamically
                    val index = adaptationSet.representations[0].getIndex()
                    if (index == null) {
                        return PeriodSeekInfo(true, 0, durationUs)
                    }
                    isIndexExplicit = isIndexExplicit or index.isExplicit()
                    val segmentCount = index.getSegmentCount(durationUs)
                    if (segmentCount == 0) {
                        seenEmptyIndex = true
                        availableStartTimeUs = 0
                        availableEndTimeUs = 0
                    } else if (!seenEmptyIndex) {
                        val firstSegmentNum = index.getFirstSegmentNum()
                        val adaptationSetAvailableStartTimeUs = index.getTimeUs(firstSegmentNum)
                        availableStartTimeUs = Math.max(availableStartTimeUs, adaptationSetAvailableStartTimeUs)
                        if (segmentCount != SabrSegmentIndex.INDEX_UNBOUNDED) {
                            val lastSegmentNum = firstSegmentNum + segmentCount - 1
                            val adaptationSetAvailableEndTimeUs = index.getTimeUs(lastSegmentNum) +
                                    index.getDurationUs(lastSegmentNum, durationUs)
                            availableEndTimeUs = Math.min(availableEndTimeUs, adaptationSetAvailableEndTimeUs)
                        }
                    }
                }
                return PeriodSeekInfo(isIndexExplicit, availableStartTimeUs, availableEndTimeUs)
            }
        }
    }

    companion object {
        /**
         * The interval in milliseconds between invocations of
         * `SourceInfoRefreshListener#onSourceInfoRefreshed(MediaSource, Timeline, Object)` when the
         * source's [Timeline] is changing dynamically (for example, for incomplete live streams).
         */
        private const val NOTIFY_MANIFEST_INTERVAL_MS = 5000

        /**
         * The minimum default start position for live streams, relative to the start of the live window.
         */
        private const val MIN_LIVE_DEFAULT_START_POSITION_US = 5000000L

        /**
         * The default presentation delay for live streams. The presentation delay is the duration by
         * which the default start position precedes the end of the live window.
         */
        private const val DEFAULT_LIVE_PRESENTATION_DELAY_MS = 30000L
    }
}
