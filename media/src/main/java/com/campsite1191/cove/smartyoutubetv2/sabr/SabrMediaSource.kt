package com.campsite1191.cove.smartyoutubetv2.sabr

import android.util.SparseArray
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Timeline
import androidx.media3.common.util.Assertions
import androidx.media3.common.util.Util
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.BaseMediaSource
import androidx.media3.exoplayer.source.CompositeSequenceableLoaderFactory
import androidx.media3.exoplayer.source.DefaultCompositeSequenceableLoaderFactory
import androidx.media3.exoplayer.source.MediaPeriod
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.Allocator
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.Loader
import androidx.media3.exoplayer.upstream.LoaderErrorThrower
import com.campsite1191.cove.smartyoutubetv2.sabr.manifest.SabrManifest
import java.io.IOException

class SabrMediaSource private constructor(
    private val manifest: SabrManifest,
    private val chunkSourceFactory: SabrChunkSource.Factory,
    private val compositeSequenceableLoaderFactory: CompositeSequenceableLoaderFactory,
    private val loadErrorHandlingPolicy: LoadErrorHandlingPolicy,
    private val livePresentationDelayMs: Long,
    private val livePresentationDelayOverridesManifest: Boolean,
    private val mediaItem: MediaItem,
    private val tag: Any?
) : BaseMediaSource() {
    private var mediaTransferListener: TransferListener? = null
    private val manifestLoadErrorThrower: LoaderErrorThrower = ManifestLoadErrorThrower()
    private var loader: Loader? = null
    private var manifestFatalError: IOException? = null
    private val periodsById = SparseArray<SabrMediaPeriod>()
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
            manifestLoadErrorThrower,
            allocator,
            compositeSequenceableLoaderFactory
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
            val liveStreamDurationUs = getNowUnixTimeUs() - Util.msToUs(manifest.availabilityStartTimeMs)
            val liveStreamEndPositionInLastPeriodUs =
                liveStreamDurationUs - Util.msToUs(manifest.getPeriod(lastPeriodIndex).startMs)
            currentEndTimeUs = Math.min(liveStreamEndPositionInLastPeriodUs, currentEndTimeUs)
            if (manifest.timeShiftBufferDepthMs != C.TIME_UNSET) {
                val timeShiftBufferDepthUs = Util.msToUs(manifest.timeShiftBufferDepthMs)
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
            windowDefaultStartPositionUs = windowDurationUs - Util.msToUs(presentationDelayForManifestMs)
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
                manifest.getPeriod(0).startMs + Util.usToMs(currentStartTimeUs)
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
        return Util.msToUs(System.currentTimeMillis())
    }

    class Factory(
        private val chunkSourceFactory: SabrChunkSource.Factory
    ) : MediaSource.Factory {
        private var loadErrorHandlingPolicy: LoadErrorHandlingPolicy = DefaultLoadErrorHandlingPolicy()
        private val compositeSequenceableLoaderFactory: DefaultCompositeSequenceableLoaderFactory =
            DefaultCompositeSequenceableLoaderFactory()
        private var livePresentationDelayMs: Long = DEFAULT_LIVE_PRESENTATION_DELAY_MS
        private var livePresentationDelayOverridesManifest: Boolean = false
        private var mediaItem: MediaItem = MediaItem.EMPTY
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
                mediaItem,
                tag
            )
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

        /**
         * Sets the [MediaItem] the source reports, e.g. to carry the video's metadata for the media session.
         */
        fun setMediaItem(mediaItem: MediaItem): Factory {
            Assertions.checkState(!isCreateCalled)
            this.mediaItem = mediaItem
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

    companion object {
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
