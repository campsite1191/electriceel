package com.campsite1191.cove.util.helpers

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.system.Os
import android.system.OsConstants
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileDescriptor
import java.io.FileOutputStream
import java.io.IOException

open class FileHelpers {
    private class FilesDir(val app: Context, val dir: File)

    companion object {
        private val TAG = FileHelpers::class.java.simpleName

        /**
         * The app's files dir, as its context gave it (see getFilesDir). Null until it's asked for.
         */
        @Volatile
        private var sFilesDir: FilesDir? = null

        fun getCacheDir(context: Context?): File? = context?.cacheDir

        fun getExternalCacheDir(context: Context?): File? {
            if (context == null) {
                return null
            }

            return context.externalCacheDir?.takeIf { it.canWrite() } ?: getExternalStorageDirectory("cache")
        }

        private fun getExternalStorageDirectory(subdir: String): File? {
            val rootDir = Environment.getExternalStorageDirectory()

            if (rootDir == null || !rootDir.canWrite()) {
                return null
            }

            return File(rootDir, subdir).also { it.mkdirs() }
        }

        /**
         * Asked of the context once. Its getFilesDir takes the context's lock each time, and a call to the system's storage service on
         * another thread holds that lock while the service makes the dirs (e.g. getExternalMediaDirs): electriceel G1VTVZX2 #4, a TCL TV
         * whose storage service was slow, the main thread reading the settings for the Home rows waited 10 s for the local backup's worker
         * to have the media dir (an ANR).
         */
        fun getFilesDir(context: Context?): File? {
            if (context == null) {
                return null
            }

            // A field of the context: no lock taken
            val app = context.applicationContext
            val filesDir = sFilesDir

            // Of another app's context, e.g. a test's, or gone (deleted with the data): asked again, the context makes it again
            if (filesDir != null && filesDir.app === app && filesDir.dir.isDirectory) {
                return filesDir.dir
            }

            val dir = context.filesDir

            if (app != null && dir != null) {
                sFilesDir = FilesDir(app, dir)
            }

            return dir
        }

        fun delete(filePath: String?): Boolean = filePath != null && delete(File(filePath))

        fun delete(sourceLocation: File?): Boolean {
            if (sourceLocation == null || !sourceLocation.exists()) {
                return false
            }

            return try {
                sourceLocation.deleteRecursively()
            } catch (ex: Exception) {
                Log.e(TAG, ex.message ?: ex.toString())
                false
            }
        }

        /**
         * Deletes the directory's children, keeping the directory itself.
         */
        fun deleteContent(sourceLocation: File?): Boolean {
            val children = sourceLocation?.listFiles() ?: return false

            var deleted = true
            for (child in children) {
                deleted = delete(child) && deleted
            }
            return deleted
        }

        fun stringToFile(content: String?, destination: File?) {
            if (content == null || destination == null) {
                return
            }

            try {
                destination.parentFile?.mkdirs()
                destination.writeText(content, Charsets.UTF_8)
            } catch (ex: IOException) {
                Log.e(TAG, ex.message ?: ex.toString())
            }
        }

        /**
         * Written beside the destination, then renamed over it: a write cut short (the app killed mid-write, or the power cut) leaves
         * the old contents, not a part of the new ones
         */
        fun stringToFileAtomic(content: String?, destination: File?) {
            if (content == null || destination == null) {
                return
            }

            val temp = File(destination.path + ".tmp")

            try {
                destination.parentFile?.mkdirs()

                FileOutputStream(temp).use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                    // On the disk before the rename: else a power cut can keep the rename and lose the contents, e.g. of the accounts
                    out.fd.sync()
                }

                if (!temp.renameTo(destination)) {
                    Log.e(TAG, "Can't rename ${temp.absolutePath} to ${destination.absolutePath}")
                    return
                }

                // The rename on the disk too: else a power cut can lose it, and the old contents come back
                syncDir(destination.parentFile)
            } catch (e: IOException) {
                e.printStackTrace()
                Log.e(TAG, e.message ?: e.toString())
                temp.delete()
            }
        }

        private fun syncDir(dir: File?) {
            if (dir == null) {
                return
            }

            var fd: FileDescriptor? = null

            try {
                val opened = Os.open(dir.path, OsConstants.O_RDONLY, 0)
                fd = opened
                Os.fsync(opened)
            } catch (e: Exception) { // ErrnoException, or none in a unit test
                Log.e(TAG, "Can't sync ${dir.path}: ${e.message}")
            } finally {
                val currentFd = fd
                if (currentFd != null) {
                    try {
                        Os.close(currentFd)
                    } catch (e: Exception) {
                        Log.e(TAG, "Can't close ${dir.path}: ${e.message}")
                    }
                }
            }
        }

        fun getFileContents(source: File?): String? {
            if (source == null || !source.exists()) {
                return null
            }

            return try {
                source.readText(Charsets.UTF_8)
            } catch (e: IOException) {
                Log.e(TAG, e.message ?: e.toString())
                null
            }
        }

        fun getFileBytes(source: File?): ByteArray? {
            if (source == null || !source.exists()) {
                return null
            }

            return try {
                source.readBytes()
            } catch (e: IOException) {
                Log.e(TAG, e.message ?: e.toString())
                null
            }
        }

        fun getFileUri(context: Context?, filePath: String?): Uri? {
            if (context == null || filePath == null) {
                return null
            }

            return try {
                FileProvider.getUriForFile(
                    context,
                    context.applicationContext.packageName + ".update_provider",
                    File(filePath)
                )
            } catch (e: IllegalArgumentException) {
                null
            }
        }

        fun getFileUri(context: Context?, filePath: File?): Uri? {
            return filePath?.let { getFileUri(context, it.absolutePath) }
        }
    }
}
