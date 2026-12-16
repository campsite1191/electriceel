package com.liskovsoft.smartyoutubetv2.sabr

import android.net.Uri
import androidx.annotation.Nullable
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.source.chunk.Chunk
import com.liskovsoft.smartyoutubetv2.sabr.manifest.SabrManifest

/**
 * Loaded while a new session is asked for (see SabrManifest#requestSessionRefresh): it makes no request, and ends once the session
 * is in or the ask failed. The next chunk is then made with what there is. A chunk source that gives no chunk isn't asked again
 * until a load ends, and the track would load no more.
 */
internal class SessionWaitChunk(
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
