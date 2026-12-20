package com.campsite1191.cove.smartyoutubetv2.common.diagnostics

import android.net.Uri
import android.os.SystemClock

import androidx.annotation.VisibleForTesting

import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.upstream.Loader
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other.CurrentLoad
import androidx.media3.datasource.TransferListener

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

import java.io.IOException
import java.util.ArrayList

/**
 * The player's requests being loaded now, each with how far it got: when it was made, when its answer's headers came, the bytes read of
 * it and when the last came (see #track). A stall tells by them whether the load it waits for trickles in or stopped. XA3TBZEF #1: no
 * video load finished for 13 s of a 16.9 s stall at 22.2 Mbps of a 27.1 Mbps format; its quality was lowered for being too slow, and
 * the reload at the lower one didn't play in 8 s either, where a load that had stopped would have wanted another connection. Whatever
 * the engine. Only the loads' requests (see Loader#getCurrentLoadable): a prefetch isn't waited for.
 */
class LoadsInFlight private constructor() {
    companion object {
        /**
         * The most told, oldest first: a track's load and the other's, a few more
         */
        @VisibleForTesting
        @JvmField
        internal val MAX_TOLD = 8

        /**
         * The most kept: every request is closed when it ends (see DataSource#close), this keeps one that wasn't from piling up
         */
        private const val MAX_KEPT = 16

        private val sLoads: MutableList<Load> = ArrayList()

        @VisibleForTesting
        @JvmField
        internal var sClock: VideoStarts.Clock = VideoStarts.Clock { SystemClock.elapsedRealtime() }

        /**
         * Its requests are told while they're loaded (see #describe)
         */
        @JvmStatic
        fun track(dataSource: DataSource): DataSource {
            return Tracker(dataSource)
        }

        /**
         * For a stall (see FormatAttempts#addStallDetails): each request loaded now, oldest first, as {load (e.g. "video chunk"), ms (since it
         * was made), openedMs (when its answer's headers came, after it was made; null till they do), bytes (read of its body), byteAgoMs
         * (since the last of them came; null for none)}. Null for none.
         */
        @JvmStatic
        @Synchronized
        fun describe(): JSONArray? {
            val now = sClock.now()
            val result = JSONArray()

            try {
                var i = 0

                while (i < sLoads.size && i < MAX_TOLD) {
                    val load = sLoads[i]
                    val openedMs = load.openedMs
                    val lastByteMs = load.lastByteMs
                    val item = JSONObject()
                    item.put("load", load.load ?: JSONObject.NULL)
                    item.put("ms", Math.max(0L, now - load.startMs))
                    item.put("openedMs", if (openedMs >= 0) Math.max(0L, openedMs - load.startMs) else JSONObject.NULL)
                    item.put("bytes", load.bytes)
                    item.put("byteAgoMs", if (lastByteMs >= 0) Math.max(0L, now - lastByteMs) else JSONObject.NULL)
                    result.put(item)
                    i++
                }
            } catch (e: JSONException) {
                throw IllegalStateException(e)
            }

            return if (result.length() > 0) result else null
        }

        /**
         * A request whose load begins with it (e.g. Connections#TRACK_SUBTITLE: a subtitle file, chunk or init chunk) is being loaded now
         */
        @JvmStatic
        @Synchronized
        fun isLoading(loadStart: String): Boolean {
            for (item in sLoads) {
                val load = item.load

                if (load != null && load.startsWith(loadStart)) {
                    return true
                }
            }

            return false
        }

        @VisibleForTesting
        @JvmStatic
        @Synchronized
        internal fun reset() {
            sLoads.clear()
        }

        @Synchronized
        private fun add(load: Load) {
            sLoads.add(load)

            if (sLoads.size > MAX_KEPT) {
                sLoads.removeAt(0)
            }
        }

        @Synchronized
        private fun remove(load: Load) {
            sLoads.remove(load)
        }
    }

    /**
     * Written on the load's thread alone: no lock for its progress
     */
    private class Load(val startMs: Long, val load: String?) {
        @Volatile
        var openedMs: Long = -1

        @Volatile
        var bytes: Long = 0

        @Volatile
        var lastByteMs: Long = -1
    }

    private class Tracker(private val mDataSource: DataSource) : DataSource {
        /**
         * Of the request open, null for none (e.g. not a load's, not a network one)
         */
        private var mLoad: Load? = null

        override fun addTransferListener(transferListener: TransferListener) {
            mDataSource.addTransferListener(transferListener)
        }

        @Throws(IOException::class)
        override fun open(dataSpec: DataSpec): Long {
            end()
            // Media3's loader tells no loadable: the load is still recorded, unnamed (see CurrentLoad)
            val loadable = CurrentLoad.getCurrentLoadable()
            val load = if (isNetwork(dataSpec)) Load(sClock.now(), Connections.describeLoad(loadable)) else null

            if (load != null) {
                mLoad = load
                add(load)
            }

            try {
                val length = mDataSource.open(dataSpec)

                if (load != null) {
                    load.openedMs = sClock.now()
                }

                return length
            } catch (e: IOException) {
                // A try of its load that ended (see LoadErrors)
                end()
                throw e
            } catch (e: RuntimeException) {
                // A try of its load that ended (see LoadErrors)
                end()
                throw e
            }
        }

        @Throws(IOException::class)
        override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
            val read = mDataSource.read(buffer, offset, readLength)
            val load = mLoad

            if (load != null && read > 0) {
                load.bytes += read
                load.lastByteMs = sClock.now()
            }

            return read
        }

        override fun getUri(): Uri? {
            return mDataSource.getUri()
        }

        override fun getResponseHeaders(): Map<String, List<String>> {
            return mDataSource.getResponseHeaders()
        }

        @Throws(IOException::class)
        override fun close() {
            try {
                mDataSource.close()
            } finally {
                end()
            }
        }

        private fun end() {
            val load = mLoad
            mLoad = null

            if (load != null) {
                remove(load)
            }
        }

        private companion object {
            /**
             * A file or an asset isn't a request
             */
            fun isNetwork(dataSpec: DataSpec): Boolean {
                val scheme = dataSpec.uri.scheme

                return "http".equals(scheme, ignoreCase = true) || "https".equals(scheme, ignoreCase = true)
            }
        }
    }
}
