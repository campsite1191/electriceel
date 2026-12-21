package com.campsite1191.cove.sharedutils.prefs

import android.util.Log
import androidx.annotation.Nullable
import com.campsite1191.cove.sharedutils.helpers.FileHelpers
import java.io.File
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * The data files written on a thread of their own (see SharedPreferencesBase#writeInBackground): one at a time, in the order given, each
 * file's newest data only. Till it's on the disk, a file's data is read from here (see SharedPreferencesBase#getData). A write on the
 * caller's thread (see #writeNow) comes after the one of the file going on, and instead of one still to come: the newest data wins.
 */
internal class BackgroundDataWrites private constructor() {
    /**
     * One give of data to write later: told apart from another by reference, whatever its data
     */
    private class Pending(val mData: String)

    companion object {
        private val TAG = BackgroundDataWrites::class.java.simpleName
        /**
         * The data still to write of each file, by its path. Guarded by itself.
         */
        private val sPending: MutableMap<String, Pending> = HashMap()
        /**
         * Held while a file is written, by its path. Guarded by itself.
         */
        private val sFileLocks: MutableMap<String, Any> = HashMap()
        private val sWriter: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "data-writes").apply { isDaemon = true }
        }

        /**
         * An exit (Runtime.exit, e.g. electriceel's own after it saved the settings, see its Utils.forceFinishTheApp) waits for the writes given
         * before it, however long they take: they were on the main thread before, ahead of the exit, and one cut short at 3 s on a slow
         * disk lost the setting just changed.
         */
        init {
            Runtime.getRuntime().addShutdownHook(Thread { await(Long.MAX_VALUE) })
        }

        /**
         * Written on the writer's thread: the data given last before its turn
         */
        @JvmStatic
        fun writeLater(file: File?, data: String?) {
            // As FileHelpers.stringToFileAtomic: nothing to write
            if (file == null || data == null) {
                return
            }

            synchronized(sPending) {
                sPending[file.getPath()] = Pending(data)
            }

            sWriter.execute { writePending(file) }
        }

        /**
         * Written on the caller's thread, after a write of the file going on: the data given to write later before it isn't written
         * after it. Till it's on the disk, that data is still read (see getPending): not the older data of the file.
         */
        @JvmStatic
        fun writeNow(file: File?, data: String?) {
            // As FileHelpers.stringToFileAtomic: nothing written, so the data given before is still to write
            if (file == null || data == null) {
                return
            }

            val path = file.getPath()

            synchronized(getLock(file)) {
                val before = synchronized(sPending) {
                    sPending[path]
                }

                FileHelpers.stringToFileAtomic(data, file)

                synchronized(sPending) {
                    // Not data given while it was written: that one is newer, and its own write follows
                    if (sPending[path] === before) {
                        sPending.remove(path)
                    }
                }
            }
        }

        /**
         * The data given to write later that isn't on the disk yet, null when there's none
         */
        @JvmStatic
        @Nullable
        fun getPending(file: File?): String? {
            if (file == null) {
                return null
            }

            synchronized(sPending) {
                val pending = sPending[file.getPath()]

                return pending?.mData
            }
        }

        /**
         * Waits for the writes given before, up to the time
         *
         * @return false when they aren't all done
         */
        @JvmStatic
        fun await(timeoutMs: Long): Boolean {
            // After every write given before: there's one thread
            val done: Future<*> = sWriter.submit(Runnable { })

            try {
                done.get(timeoutMs, TimeUnit.MILLISECONDS)
                return true
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
            } catch (e: ExecutionException) {
                Log.e(TAG, String.format("The data writes aren't done: %s", e.toString()))
            } catch (e: TimeoutException) {
                Log.e(TAG, String.format("The data writes aren't done: %s", e.toString()))
            }

            return false
        }

        @JvmStatic
        private fun writePending(file: File) {
            val path = file.getPath()

            synchronized(getLock(file)) {
                val pending = synchronized(sPending) {
                    sPending[path]
                }

                // Written already: by the write of newer data given before this one's turn, or by one on another thread (see writeNow)
                if (pending == null) {
                    return
                }

                FileHelpers.stringToFileAtomic(pending.mData, file)

                synchronized(sPending) {
                    // Not newer data given meanwhile: its own write follows
                    if (sPending[path] === pending) {
                        sPending.remove(path)
                    }
                }
            }
        }

        @JvmStatic
        private fun getLock(file: File): Any {
            return synchronized(sFileLocks) {
                val path = file.getPath()
                val lock = sFileLocks[path]

                if (lock != null) {
                    lock
                } else {
                    val newLock = Any()
                    sFileLocks[path] = newLock
                    newLock
                }
            }
        }
    }
}
