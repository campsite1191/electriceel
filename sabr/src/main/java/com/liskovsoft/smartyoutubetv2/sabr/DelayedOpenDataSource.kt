package com.liskovsoft.smartyoutubetv2.sabr

import android.net.Uri
import android.os.SystemClock
import androidx.annotation.Nullable
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.IOException
import java.io.InterruptedIOException

/**
 * Opens no earlier than a time (elapsed realtime): a live stream's request for a segment that doesn't exist yet (see
 * maybeWaitForLiveSegment), or an init request the server asked to wait for (see maybeWaitForInit). The wait ends early when the
 * load is canceled (the loader interrupts its thread).
 */
internal class DelayedOpenDataSource(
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

