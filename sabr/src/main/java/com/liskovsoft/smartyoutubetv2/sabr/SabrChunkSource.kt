/*
 * Copyright (C) 2016 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.liskovsoft.smartyoutubetv2.sabr

import android.os.SystemClock
import androidx.annotation.Nullable
import androidx.media3.common.Format
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.source.chunk.ChunkSource
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.LoaderErrorThrower
import com.liskovsoft.smartyoutubetv2.sabr.PlayerEmsgHandler.PlayerTrackEmsgHandler
import com.liskovsoft.smartyoutubetv2.sabr.manifest.SabrManifest

/**
 * An {@link ChunkSource} for DASH streams.
 */
interface SabrChunkSource : ChunkSource {
    /** Factory for {@link SabrChunkSource}s. */
    interface Factory {
        /**
         * @param manifestLoaderErrorThrower Throws errors affecting loading of manifests.
         * @param manifest The initial manifest.
         * @param periodIndex The index of the corresponding period in the manifest.
         * @param adaptationSetIndices The indices of the corresponding adaptation sets in the period.
         * @param trackSelection The track selection.
         * @param elapsedRealtimeOffsetMs If known, an estimate of the instantaneous difference between
         *     server-side unix time and {@link SystemClock#elapsedRealtime()} in milliseconds,
         *     specified as the server's unix time minus the local elapsed time. If unknown, set to 0.
         * @param enableEventMessageTrack Whether to output an event message track.
         * @param closedCaptionFormats The {@link Format Formats} of closed caption tracks to be output.
         * @param transferListener The transfer listener which should be informed of any data transfers.
         *     May be null if no listener is available.
         * @return The created {@link SabrChunkSource}.
         */
        fun createSabrChunkSource(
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
        ): SabrChunkSource
    }

    /**
     * Updates the manifest.
     *
     * @param newManifest The new manifest.
     */
    fun updateManifest(newManifest: SabrManifest, periodIndex: Int)

    /**
     * Updates the track selection.
     *
     * @param trackSelection The new track selection instance. Must be equivalent to the previous one.
     */
    fun updateTrackSelection(trackSelection: ExoTrackSelection)

    companion object {
        /** {@link androidx.media3.datasource.DataSpec} flag of a SABR init request (Media3 dropped ExoPlayer 2's). */
        const val FLAG_INITIALIZATION = 1 shl 16

        /** {@link androidx.media3.datasource.DataSpec} flag of a media request right after a seek (see FLAG_INITIALIZATION). */
        const val FLAG_AFTER_SEEK = 1 shl 17

        /**
         * {@link androidx.media3.datasource.DataSpec} flag of a non-live media request, to be watched for crawling (see
         * FLAG_INITIALIZATION). Media3's DASH chunk source sets no such flag, so only SABR's requests are watched.
         */
        const val FLAG_MEDIA_AT_LINE_SPEED = 1 shl 18
    }
}
