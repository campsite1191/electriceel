package com.liskovsoft.smartyoutubetv2.sabr

import android.os.Handler
import android.os.Looper
import android.os.Message
import androidx.annotation.Nullable
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Metadata
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.FormatHolder
import androidx.media3.exoplayer.drm.DrmSessionEventListener
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SampleQueue
import androidx.media3.exoplayer.source.chunk.Chunk
import androidx.media3.exoplayer.upstream.Allocator
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.TrackOutput.CryptoData
import androidx.media3.extractor.metadata.MetadataInputBuffer
import androidx.media3.extractor.metadata.emsg.EventMessage
import androidx.media3.extractor.metadata.emsg.EventMessageDecoder
import com.liskovsoft.smartyoutubetv2.sabr.manifest.SabrManifest
import java.util.TreeMap

class PlayerEmsgHandler(
    private var manifest: SabrManifest,
    private val playerEmsgCallback: PlayerEmsgCallback,
    private val allocator: Allocator
) : Handler.Callback {
    /** Callbacks for player emsg events encountered during DASH live stream. */
    interface PlayerEmsgCallback {
        /** Called when the current manifest should be refreshed. */
        fun onDashManifestRefreshRequested()

        /**
         * Called when the manifest with the publish time has been expired.
         *
         * @param expiredManifestPublishTimeUs The manifest publish time that has been expired.
         */
        fun onDashManifestPublishTimeExpired(expiredManifestPublishTimeUs: Long)
    }

    private val drmEventDispatcher: DrmSessionEventListener.EventDispatcher
    private val decoder: EventMessageDecoder = EventMessageDecoder()
    private val handler: Handler
    private val manifestPublishTimeToExpiryTimeUs = TreeMap<Long, Long>()

    private var expiredManifestPublishTimeUs: Long = 0
    private var lastLoadedChunkEndTimeUs: Long = 0
    private var lastLoadedChunkEndTimeBeforeRefreshUs: Long = 0
    private var isWaitingForManifestRefresh = false
    private var released = false

    /**
     * @param manifest The initial manifest.
     * @param playerEmsgCallback The callback that this event handler can invoke when handling emsg
     *     messages that generate DASH media source events.
     * @param allocator An [Allocator] from which allocations can be obtained.
     */
    init {
        handler = Util.createHandler(Looper.getMainLooper(), /* callback= */ this)
        // SABR streams are not encrypted: the DRM events SampleQueue reports to go nowhere.
        drmEventDispatcher = DrmSessionEventListener.EventDispatcher()
            .withParameters(0, MediaSource.MediaPeriodId(Object()))
        drmEventDispatcher.addEventListener(handler, object : DrmSessionEventListener {})
    }

    /**
     * Updates the [SabrManifest] that this handler works on.
     *
     * @param newManifest The updated manifest.
     */
    fun updateManifest(newManifest: SabrManifest) {
        isWaitingForManifestRefresh = false
        expiredManifestPublishTimeUs = C.TIME_UNSET
        manifest = newManifest
        removePreviouslyExpiredManifestPublishTimeValues()
    }

    internal fun maybeRefreshManifestBeforeLoadingNextChunk(presentationPositionUs: Long): Boolean {
        if (!manifest.dynamic) {
            return false
        }

        if (isWaitingForManifestRefresh) {
            return true
        }

        var manifestRefreshNeeded = false
        // Find the smallest publishTime (greater than or equal to the current manifest's publish time)
        // that has a corresponding expiry time.
        val expiredEntry = ceilingExpiryEntryForPublishTime(manifest.publishTimeMs)

        if (expiredEntry != null) {
            val expiredPointUs = expiredEntry.value

            if (expiredPointUs < presentationPositionUs) {
                expiredManifestPublishTimeUs = expiredEntry.key
                notifyManifestPublishTimeExpired()
                manifestRefreshNeeded = true
            }
        }

        if (manifestRefreshNeeded) {
            maybeNotifyDashManifestRefreshNeeded()
        }

        return manifestRefreshNeeded
    }

    /**
     * For live streaming with emsg event stream, forward seeking can seek pass the emsg messages that
     * signals end-of-stream or Manifest expiry, which results in load error. In this case, we should
     * notify the Dash media source to refresh its manifest.
     *
     * @param chunk The chunk whose load encountered the error.
     * @return True if manifest refresh has been requested, false otherwise.
     */
    internal fun maybeRefreshManifestOnLoadingError(chunk: Chunk): Boolean {
        if (!manifest.dynamic) {
            return false
        }

        if (isWaitingForManifestRefresh) {
            return true
        }

        val isAfterForwardSeek =
            lastLoadedChunkEndTimeUs != C.TIME_UNSET && lastLoadedChunkEndTimeUs < chunk.startTimeUs

        if (isAfterForwardSeek) {
            // if we are after a forward seek, and the playback is dynamic with embedded emsg stream,
            // there's a chance that we have seek over the emsg messages, in which case we should ask
            // media source for a refresh.
            maybeNotifyDashManifestRefreshNeeded()
            return true
        }

        return false
    }

    /**
     * Called when the a new chunk in the current media stream has been loaded.
     *
     * @param chunk The chunk whose load has been completed.
     */
    internal fun onChunkLoadCompleted(chunk: Chunk) {
        if (lastLoadedChunkEndTimeUs != C.TIME_UNSET || chunk.endTimeUs > lastLoadedChunkEndTimeUs) {
            lastLoadedChunkEndTimeUs = chunk.endTimeUs
        }
    }

    @Nullable
    private fun ceilingExpiryEntryForPublishTime(publishTimeMs: Long): Map.Entry<Long, Long>? {
        return manifestPublishTimeToExpiryTimeUs.ceilingEntry(publishTimeMs)
    }

    private fun removePreviouslyExpiredManifestPublishTimeValues() {
        val it = manifestPublishTimeToExpiryTimeUs.entries.iterator()

        while (it.hasNext()) {
            val entry = it.next()

            if (entry.key < manifest.publishTimeMs) {
                it.remove()
            }
        }
    }

    private fun notifyManifestPublishTimeExpired() {
        playerEmsgCallback.onDashManifestPublishTimeExpired(expiredManifestPublishTimeUs)
    }

    /** Requests DASH media manifest to be refreshed if necessary. */
    private fun maybeNotifyDashManifestRefreshNeeded() {
        if (lastLoadedChunkEndTimeBeforeRefreshUs != C.TIME_UNSET &&
            lastLoadedChunkEndTimeBeforeRefreshUs == lastLoadedChunkEndTimeUs
        ) {
            // Already requested manifest refresh.
            return
        }

        isWaitingForManifestRefresh = true
        lastLoadedChunkEndTimeBeforeRefreshUs = lastLoadedChunkEndTimeUs
        playerEmsgCallback.onDashManifestRefreshRequested()
    }

    /** Returns a [TrackOutput] that emsg messages could be written to. */
    fun newPlayerTrackEmsgHandler(): PlayerTrackEmsgHandler {
        // SABR periods have no DRM session manager: null, as Media3's DASH emsg handler allows.
        return PlayerTrackEmsgHandler(allocator, null, drmEventDispatcher)
    }

    /** Release this emsg handler. It should not be reused after this call. */
    fun release() {
        released = true
    }

    override fun handleMessage(message: Message): Boolean {
        if (released) {
            return true
        }

        return false
    }

    /** Handles emsg messages for a specific track for the player. */
    inner class PlayerTrackEmsgHandler(
        allocator: Allocator,
        @Nullable drmSessionManager: DrmSessionManager?,
        eventDispatcher: DrmSessionEventListener.EventDispatcher
    ) : SampleQueue(allocator, drmSessionManager, eventDispatcher) {
        private val formatHolder = FormatHolder()
        private val buffer = MetadataInputBuffer()

        override fun sampleMetadata(
            timeUs: Long,
            flags: Int,
            size: Int,
            offset: Int,
            @Nullable encryptionData: CryptoData?
        ) {
            super.sampleMetadata(timeUs, flags, size, offset, encryptionData)
            parseAndDiscardSamples()
        }

        /**
         * For live streaming, check if the DASH manifest is expired before the next segment start time.
         * If it is, the DASH media source will be notified to refresh the manifest.
         *
         * @param presentationPositionUs The next load position in presentation time.
         * @return True if manifest refresh has been requested, false otherwise.
         */
        fun maybeRefreshManifestBeforeLoadingNextChunk(presentationPositionUs: Long): Boolean {
            return this@PlayerEmsgHandler.maybeRefreshManifestBeforeLoadingNextChunk(
                presentationPositionUs
            )
        }

        /**
         * Called when the a new chunk in the current media stream has been loaded.
         *
         * @param chunk The chunk whose load has been completed.
         */
        fun onChunkLoadCompleted(chunk: Chunk) {
            this@PlayerEmsgHandler.onChunkLoadCompleted(chunk)
        }

        /**
         * For live streaming with emsg event stream, forward seeking can seek pass the emsg messages
         * that signals end-of-stream or Manifest expiry, which results in load error. In this case, we
         * should notify the Dash media source to refresh its manifest.
         *
         * @param chunk The chunk whose load encountered the error.
         * @return True if manifest refresh has been requested, false otherwise.
         */
        fun maybeRefreshManifestOnLoadingError(chunk: Chunk): Boolean {
            return this@PlayerEmsgHandler.maybeRefreshManifestOnLoadingError(chunk)
        }

        /** Release this track emsg handler. It should not be reused after this call. */
        override fun release() {
            reset()
            super.release()
        }

        private fun parseAndDiscardSamples() {
            while (true) {
                val inputBuffer = dequeueSample() ?: break
                val eventTimeUs = inputBuffer.timeUs
                val metadata = decoder.decode(inputBuffer)

                if (metadata == null) {
                    continue
                }

                val eventMessage = metadata.get(0) as EventMessage

                if (isPlayerEmsgEvent(eventMessage.schemeIdUri, eventMessage.value)) {
                    parsePlayerEmsgEvent(eventTimeUs, eventMessage)
                }
            }

            discardToRead()
        }

        private fun parsePlayerEmsgEvent(eventTimeUs: Long, eventMessage: EventMessage) {
            // NOP
        }

        @Nullable
        private fun dequeueSample(): MetadataInputBuffer? {
            buffer.clear()
            val result = read(formatHolder, buffer, 0, false)

            if (result == C.RESULT_BUFFER_READ) {
                buffer.flip()
                return buffer
            }

            return null
        }
    }

    /** Holds information related to a manifest expiry event. */
    private class ManifestExpiryEventInfo(
        @JvmField val eventTimeUs: Long,
        @JvmField val manifestPublishTimeMsInEmsg: Long
    )

    companion object {
        /**
         * Returns whether an event with given schemeIdUri and value is a DASH emsg event targeting the
         * player.
         */
        @JvmStatic
        fun isPlayerEmsgEvent(schemeIdUri: String, value: String): Boolean {
            return "urn:mpeg:sabr:event:2025" == schemeIdUri &&
                    ("1" == value || "2" == value || "3" == value)
        }
    }
}
