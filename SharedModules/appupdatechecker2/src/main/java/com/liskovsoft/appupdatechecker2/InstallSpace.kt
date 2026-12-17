package com.liskovsoft.appupdatechecker2

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import androidx.annotation.WorkerThread
import java.io.File
import java.io.IOException
import java.util.HashMap
import java.util.Locale
import java.util.zip.ZipFile

/**
 * Whether the device's storage (/data) has room for the update: its download, then what the system's install takes. The installer
 * doesn't say why it failed: SmartTube #6654, a Shield with 37 MB free got "App not installed", as for a broken apk.<br/>
 * Each step must leave the system's low-storage reserve free (5 % of /data, at most 500 MiB), and the install takes 2 copies of the
 * apk and its native libraries:<br/>
 * - Android 11 (Android_TV_11, 2026-12-14, a 41.1 MiB apk on 5.81 GiB of /data, the reserve 297.6 MiB): the installer copies the apk
 * to a file of its own before it asks, then into the install session. It failed at 375 MiB free and went through at 385, the reserve
 * and 2 copies being 379.8 MiB; the emulator's x86 had none of the apk's libraries.<br/>
 * - Android 14 (the onn 4K Pro, 2026-12-14, 25.2 GiB of /data, the reserve 500 MiB): the installer writes the apk into the session at
 * once, then its commit checks the room for the installed size, the apk and its libraries for the device's ABI (20.1 MiB of
 * armeabi-v7a ones), though both are written already. It failed at 560.3 and 595.3 MiB free ("INSTALL_FAILED_INSUFFICIENT_STORAGE:
 * Failed to override installation location") and went through at 615.4, the reserve, 2 copies and the libraries being 602.3 MiB.<br/>
 * The system's own sum of the room is {@link StorageManager#getAllocatableBytes}: what's free and the other apps' cache it would
 * clear, less the reserve.
 */
class InstallSpace private constructor(
    private val mApkBytes: Long,
    private val mCopies: Int,
    private val mLibBytes: Long,
    private val mFreeBytes: Long,
    private val mAllocatableBytes: Long,
    private val mTotalBytes: Long,
    private val mNeededBytes: Long,
    private val mIsShort: Boolean,
) {
    /**
     * What the storage has, as the system tells it
     */
    class Disk(
        /**
         * What an app can write: File#getUsableSpace
         */
        @JvmField val freeBytes: Long,
        @JvmField val totalBytes: Long,
        /**
         * StorageManager#getAllocatableBytes (Android 8+), -1 when not known
         */
        @JvmField val allocatableBytes: Long,
    )

    /**
     * There's no room for it: the installer would fail ("App not installed")
     */
    fun isShort(): Boolean {
        return mIsShort
    }

    fun getApkBytes(): Long {
        return mApkBytes
    }

    /**
     * Of the apk to be written: the installer's, and the download when it's to come
     */
    fun getCopies(): Int {
        return mCopies
    }

    /**
     * Of the apk's native libraries the install counts (see #nativeLibBytes), 0 before its download
     */
    fun getLibBytes(): Long {
        return mLibBytes
    }

    /**
     * What an app can write on /data, with the space the download gives back (see #forDownload)
     */
    fun getFreeBytes(): Long {
        return mFreeBytes
    }

    /**
     * The system's sum of what can be written (StorageManager#getAllocatableBytes), with the space the download gives back; -1 below
     * Android 8
     */
    fun getAllocatableBytes(): Long {
        return mAllocatableBytes
    }

    /**
     * Of /data
     */
    fun getTotalBytes(): Long {
        return mTotalBytes
    }

    /**
     * The free space (see #getFreeBytes) it takes: the copies, the libraries and the system's reserve, less the cache the system would
     * clear
     */
    fun getNeededBytes(): Long {
        return mNeededBytes
    }

    override fun toString(): String {
        return String.format(
            Locale.US, "%.1f MiB free, %.1f MiB needed for %d copies of a %.1f MiB apk and %.1f MiB of its libraries",
            mFreeBytes.toDouble() / MIB, mNeededBytes.toDouble() / MIB, mCopies, mApkBytes.toDouble() / MIB,
            mLibBytes.toDouble() / MIB,
        )
    }

    companion object {
        private const val MIB = 1024L * 1024
        private const val MAX_RESERVE_BYTES = 500L * MIB

        @Nullable
        private var sTestDisk: Disk? = null

        /**
         * For the apk downloaded, of that size: the installer's copies (see #installerCopies) and its native libraries (see
         * #nativeLibBytes). Null when the storage can't be read. Asks the system's storage service: not on the main thread.
         */
        @JvmStatic
        @Nullable
        @WorkerThread
        fun forInstall(context: Context?, apkBytes: Long, libBytes: Long): InstallSpace? {
            val disk = readDisk(context)

            return if (disk != null) {
                of(apkBytes, installerCopies(Build.VERSION.SDK_INT), libBytes, disk, 0L, Build.VERSION.SDK_INT)
            } else {
                null
            }
        }

        /**
         * For the apk about to be downloaded, of that size: its download and the installer's copies. Its libraries aren't known before it
         * is: the check before the install counts them. Null when the storage can't be read. Asks the system's storage service: not on
         * the main thread.
         *
         * @param freedBytes of the file the download overwrites, 0 for none: its space comes back as the download begins
         */
        @JvmStatic
        @Nullable
        @WorkerThread
        fun forDownload(context: Context?, apkBytes: Long, freedBytes: Long): InstallSpace? {
            val disk = readDisk(context)

            return if (disk != null) {
                of(apkBytes, installerCopies(Build.VERSION.SDK_INT) + 1, 0L, disk, freedBytes, Build.VERSION.SDK_INT)
            } else {
                null
            }
        }

        /**
         * The copies of the apk the install takes (see the class): 2 on Android 8 and up. Android 7 isn't measured: 1, the copy the
         * system's check of the space counts, so a refusal there is one the installer would have made.
         */
        @JvmStatic
        @VisibleForTesting
        fun installerCopies(sdkInt: Int): Int {
            return if (sdkInt >= 26) 2 else 1
        }

        /**
         * Of the apk's native libraries for the device's ABI, the first of abis it has any for, as the system picks them: the installed
         * size the system checks the room for counts them, though they stay in the apk. 0 for none, or when the apk can't be read. Reads
         * the apk's entries: not on the main thread.
         *
         * @param abis the device's, most preferred first (Build#SUPPORTED_ABIS)
         */
        @JvmStatic
        @WorkerThread
        fun nativeLibBytes(apk: File?, abis: Array<out String>?): Long {
            val bytesByAbi = HashMap<String, Long>()

            try {
                ZipFile(apk!!).use { zip ->
                    val entries = zip.entries()

                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        val name = entry.name
                        // lib/<abi>/<name>.so
                        val abiEnd = if (name.startsWith("lib/") && name.endsWith(".so")) name.indexOf('/', 4) else -1

                        if (abiEnd > 4) {
                            val abi = name.substring(4, abiEnd)
                            val bytes = bytesByAbi[abi]
                            bytesByAbi[abi] = (bytes ?: 0L) + Math.max(0L, entry.size)
                        }
                    }
                }
            } catch (e: IOException) {
                return 0
            } catch (e: RuntimeException) {
                return 0
            }

            for (abi in abis!!) {
                val bytes = bytesByAbi[abi]

                if (bytes != null) {
                    return bytes
                }
            }

            return 0
        }

        /**
         * The space the system keeps free, which an install can't use (StorageManager#getStorageLowBytes): 5 % of /data on Android 8 and
         * up, 10 % on 7, at most 500 MiB
         */
        @JvmStatic
        @VisibleForTesting
        fun reserveBytes(totalBytes: Long, sdkInt: Int): Long {
            return Math.min(totalBytes * (if (sdkInt >= 26) 5 else 10) / 100, MAX_RESERVE_BYTES)
        }

        /**
         * @param copies     of the apk to be written
         * @param libBytes   of its native libraries, counted by the install too (see #nativeLibBytes)
         * @param freedBytes given back before they're written (see #forDownload)
         */
        @JvmStatic
        @VisibleForTesting
        fun of(
            apkBytes: Long,
            copies: Int,
            libBytes: Long,
            disk: Disk,
            freedBytes: Long,
            sdkInt: Int,
        ): InstallSpace {
            val needed = copies * apkBytes + libBytes
            val free = disk.freeBytes + freedBytes
            val reserve = reserveBytes(disk.totalBytes, sdkInt)
            // Below Android 8 the system can't be asked: what's free less the reserve, without the cache it would clear
            val allocatable = if (disk.allocatableBytes >= 0) disk.allocatableBytes + freedBytes else Math.max(0L, free - reserve)
            // As the user sees it (Settings - Storage): the free space it takes. Of the system's sum when it has one; when it's 0, all that
            // was free went into the reserve, and the cache it would clear isn't known: the reserve and what's needed.
            val neededFree = if (allocatable > 0) free + needed - allocatable else needed + reserve

            return InstallSpace(
                apkBytes, copies, libBytes, free, if (disk.allocatableBytes >= 0) allocatable else -1L, disk.totalBytes,
                Math.max(neededFree, needed), allocatable < needed,
            )
        }

        @Nullable
        private fun readDisk(context: Context?): Disk? {
            if (sTestDisk != null) {
                return sTestDisk
            }

            try {
                val data = Environment.getDataDirectory()
                var allocatable = -1L

                if (Build.VERSION.SDK_INT >= 26) {
                    val storage: StorageManager? = context!!.getSystemService(StorageManager::class.java)

                    if (storage != null) {
                        allocatable = storage.getAllocatableBytes(StorageManager.UUID_DEFAULT)
                    }
                }

                val dataDir = data!!
                val total = dataDir.totalSpace

                // 0 when it can't be read
                return if (total > 0) Disk(dataDir.usableSpace, total, allocatable) else null
            } catch (e: IOException) { // e.g. a vendor's storage service that fails
                return null
            } catch (e: RuntimeException) {
                return null
            }
        }

        /**
         * The storage tests see, null for the device's
         */
        @JvmStatic
        @VisibleForTesting
        fun useForTesting(@Nullable disk: Disk?) {
            sTestDisk = disk
        }
    }
}
