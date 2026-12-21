package com.campsite1191.cove.sharedutils.helpers

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Build.VERSION
import android.os.Environment
import android.system.Os
import android.system.OsConstants
import android.text.TextUtils
import android.util.Log
import androidx.core.content.FileProvider
import org.apache.commons.io.IOUtils
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileDescriptor
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.SequenceInputStream
import java.nio.charset.Charset
import java.util.Arrays

open class FileHelpers {
    private class FilesDir(val mApp: Context, val mDir: File)

    fun interface CopyFiler {
        fun filter(fileName: File): Boolean
    }

    companion object {
        private val TAG = FileHelpers::class.java.simpleName

        /**
         * The app's files dir, as its context gave it (see getFilesDir). Null until it's asked for.
         */
        @Volatile
        private var sFilesDir: FilesDir? = null

        @JvmStatic
        fun getDownloadDir(context: Context?): File? {
            return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        }

        @JvmStatic
        fun getCacheDir(context: Context?): File? {
            if (context == null) {
                return null
            }

            return context.getCacheDir()
        }

        @JvmStatic
        fun getExternalCacheDir(context: Context?): File? {
            if (context == null) {
                return null
            }

            var cacheDir: File? = context.getExternalCacheDir()

            if (cacheDir == null || !cacheDir.canWrite()) {
                // No storage, try to use internal one
                cacheDir = getExternalStorageDirectory("cache")
            }

            return cacheDir
        }

        /**
         * Asked of the context once. Its getFilesDir takes the context's lock each time, and a call to the system's storage service on
         * another thread holds that lock while the service makes the dirs (e.g. getExternalMediaDirs): electriceel G1VTVZX2 #4, a TCL TV
         * whose storage service was slow, the main thread reading the settings for the Home rows waited 10 s for the local backup's worker
         * to have the media dir (an ANR).
         */
        @JvmStatic
        fun getFilesDir(context: Context?): File? {
            if (context == null) {
                return null
            }

            // A field of the context: no lock taken
            val app = context.getApplicationContext()
            val filesDir = sFilesDir

            // Of another app's context, e.g. a test's, or gone (deleted with the data): asked again, the context makes it again
            if (filesDir != null && filesDir.mApp === app && filesDir.mDir.isDirectory) {
                return filesDir.mDir
            }

            val dir = context.getFilesDir()

            if (app != null && dir != null) {
                sFilesDir = FilesDir(app, dir)
            }

            return dir
        }

        @JvmStatic
        fun getExternalFilesDir(context: Context?): File? {
            if (context == null) {
                return null
            }

            var filesDir: File? = context.getExternalFilesDir(null)

            if (filesDir == null || !filesDir.canWrite()) {
                // No storage, try to use internal one
                filesDir = getExternalStorageDirectory("files")
            }

            return filesDir
        }

        @JvmStatic
        fun getExternalMediaDirectory(context: Context?): File {
            var result: File? = null

            if (VERSION.SDK_INT >= 21) {
                val dirs = context!!.getExternalMediaDirs()
                if (dirs != null && dirs.isNotEmpty()) {
                    result = dirs[0]
                }
            }

            val mediaDir = result ?: File(
                Environment.getExternalStorageDirectory(),
                "Android/media/" + context!!.getPackageName()
            )

            if (!mediaDir.exists()) {
                mediaDir.mkdirs()
            }

            return mediaDir
        }

        @JvmStatic
        private fun getExternalStorageDirectory(subdir: String?): File? {
            if (TextUtils.isEmpty(subdir)) {
                return null
            }

            val sub = subdir ?: return null
            val rootDir = Environment.getExternalStorageDirectory()

            if (rootDir == null || !rootDir.canWrite()) {
                return null
            }

            val storagePath = File(rootDir, sub)

            if (!storagePath.exists()) {
                storagePath.mkdirs()
            }

            return storagePath
        }

        /**
         * Note: we cannot use an application context here
         * @param context only Activity context is supported
         */
        @JvmStatic
        fun checkCachePermissions(context: Context?) {
            var cacheDir: File? = null

            try {
                // Android 6.0 fix (providers not supported)
                cacheDir = context!!.getExternalCacheDir()
            } catch (e: ArrayIndexOutOfBoundsException) { // Fix for Hisilicon (HiDPTAndroid Hi3751V553, Android 7)
                e.printStackTrace()
            }

            if (cacheDir == null || !cacheDir.canWrite()) { // no storage, try to use internal one
                cacheDir = Environment.getExternalStorageDirectory()

                if (cacheDir == null || !cacheDir.canWrite()) {
                    if (VERSION.SDK_INT <= 23) {
                        // On Android 6.0 we can't use file providers so we need to ask a permissions
                        PermissionHelpers.verifyStoragePermissions(context) // should be an Activity context
                    }
                }
            }
        }

        @JvmStatic
        fun getBackupDir(context: Context?): File {
            return File(Environment.getExternalStorageDirectory(), String.format("data/%s", context!!.getPackageName()))
        }

        /**
         * NOTE: App should have permission to access device storage
         */
        @JvmStatic
        fun isEmpty(dir: File?): Boolean {
            return dir == null || listFileTree(dir).isEmpty()
        }

        /**
         * NOTE: App should have permission to access device storage
         */
        @JvmStatic
        @JvmSuppressWildcards
        fun listFileTree(dir: File?): Collection<File> {
            val fileTree = HashSet<File>()

            if (dir == null) {
                return fileTree
            }

            val files = dir.listFiles()

            if (files == null) {
                return fileTree
            }

            for (entry in files) {
                if (entry.isFile) {
                    fileTree.add(entry)
                } else {
                    fileTree.addAll(listFileTree(entry))
                }
            }

            return fileTree
        }

        /**
         * Deletes cache of the app
         */
        @JvmStatic
        fun deleteCache(context: Context?) {
            deleteContent(getCacheDir(context))
            deleteContent(getExternalCacheDir(context))
        }

        @JvmStatic
        fun delete(filePath: String?): Boolean {
            return filePath != null && delete(File(filePath))
        }

        @JvmStatic
        fun delete(sourceLocation: File?): Boolean {
            return deleteRecursive(sourceLocation, true)
        }

        @JvmStatic
        fun deleteContent(sourceLocation: File?): Boolean {
            return deleteRecursive(sourceLocation, false)
        }

        @JvmStatic
        private fun deleteRecursive(sourceLocation: File?, deleteRoot: Boolean): Boolean {
            return deleteRecursive(sourceLocation, deleteRoot, 0)
        }

        /**
         * Use level to prevent StackOverflowError
         */
        @JvmStatic
        private fun deleteRecursive(sourceLocation: File?, deleteRoot: Boolean, level: Int): Boolean {
            if (sourceLocation != null && sourceLocation.isDirectory) {
                val children = sourceLocation.list()
                if (children != null && level < 10) { // Android 4.4 fix, prevent stack overflow
                    for (child in children) {
                        val success = deleteRecursive(File(sourceLocation, child), true, level + 1)
                        if (!success) {
                            return false
                        }
                    }
                }
                return !deleteRoot || deleteSafe(sourceLocation)
            } else if (sourceLocation != null && sourceLocation.isFile) {
                return deleteSafe(sourceLocation)
            } else {
                return false
            }
        }

        @JvmStatic
        private fun deleteSafe(file: File): Boolean {
            return try {
                file.delete()
            } catch (ex: Exception) {
                true
            }
        }

        @JvmStatic
        fun deleteByPrefix(directory: File?, prefix: String?) {
            if (directory == null) {
                return
            }

            val files = directory.listFiles()

            if (files == null) {
                return
            }

            for (file in files) {
                if (file != null && file.isDirectory) {
                    deleteByPrefix(file, prefix)
                } else if (file != null && file.isFile && file.getName().startsWith(prefix!!)) {
                    file.delete()
                }
            }
        }

        @JvmStatic
        fun copy(sourceLocation: File, targetLocation: File) {
            copy(sourceLocation, targetLocation, null, null)
        }

        @JvmStatic
        fun copy(sourceLocation: File, targetLocation: File, fileFiler: CopyFiler?, dirFiler: CopyFiler?) {
            copyRecursive(sourceLocation, targetLocation, fileFiler, dirFiler, sourceLocation)
        }

        @JvmStatic
        private fun copyRecursive(
            sourceLocation: File,
            targetLocation: File,
            fileFiler: CopyFiler?,
            dirFiler: CopyFiler?,
            rootLocation: File
        ) {
            var isRoot = false

            if (rootLocation.isDirectory) {
                isRoot = Helpers.equals(
                    if (sourceLocation.isDirectory) sourceLocation else sourceLocation.parentFile,
                    rootLocation
                )
            }

            if (sourceLocation.isDirectory) {
                if (isRoot || (dirFiler?.filter(sourceLocation) ?: true)) {
                    copyDirectory(sourceLocation, targetLocation, fileFiler, dirFiler, rootLocation)
                }
            } else {
                try {
                    if ((dirFiler == null || !isRoot) && (fileFiler?.filter(sourceLocation) ?: true)) {
                        copyFile(sourceLocation, targetLocation)
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Unable to copy: " + e.message)
                    e.printStackTrace()
                }
            }
        }

        @JvmStatic
        fun copy(source: InputStream?, destination: File) {
            val parent = destination.parentFile
            if (parent != null && !parent.exists()) {
                parent.mkdirs()
            }

            try {
                IOUtils.copy(source, FileOutputStream(destination))
            } catch (e: IOException) {
                e.printStackTrace()
            }
        }

        @JvmStatic
        private fun copyDirectory(
            source: File,
            target: File,
            fileFiler: CopyFiler?,
            dirFiler: CopyFiler?,
            rootLocation: File
        ) {
            if (!target.exists()) {
                target.mkdirs()
            }

            val list = source.list()

            if (list == null) {
                Log.w(TAG, "Seems that read permissions not granted for file: " + source.absolutePath)
                return
            }

            for (f in list) {
                copyRecursive(File(source, f), File(target, f), fileFiler, dirFiler, rootLocation)
            }
        }

        @JvmStatic
        @Throws(IOException::class)
        private fun copyFile(source: File, target: File) {
            FileInputStream(source).use { input ->
                FileOutputStream(target).use { output ->
                    val buf = ByteArray(1024)
                    var length = input.read(buf)
                    while (length > 0) {
                        output.write(buf, 0, length)
                        length = input.read(buf)
                    }
                }
            }
        }

        @JvmStatic
        fun streamToFile(`is`: InputStream?, destination: File?) {
            if (`is` == null || destination == null) {
                return
            }

            var fos: FileOutputStream? = null

            try {
                val parent = destination.parentFile
                if (parent != null) {
                    parent.mkdirs() // create dirs tree
                }
                destination.createNewFile() // create empty file

                val output = FileOutputStream(destination)
                fos = output

                val buffer = ByteArray(1024)
                var len1 = `is`.read(buffer)
                while (len1 != -1) {
                    output.write(buffer, 0, len1)
                    len1 = `is`.read(buffer)
                }
            } catch (ex: FileNotFoundException) {
                Log.e(TAG, String.format("Open file failed: Seemed EACCES (Permission denied): %s", ex.message))
            } catch (ex: IOException) {
                ex.printStackTrace()
                Log.e(TAG, ex.message ?: ex.toString())
            } finally {
                closeStream(fos)
                closeStream(`is`)
            }
        }

        @JvmStatic
        fun stringToFile(`is`: String?, destination: File?) {
            streamToFile(toStream(`is`), destination)
        }

        /**
         * Written beside the destination, then renamed over it: a write cut short (the app killed mid-write, or the power cut) leaves
         * the old contents, not a part of the new ones
         */
        @JvmStatic
        fun stringToFileAtomic(content: String?, destination: File?) {
            if (content == null || destination == null) {
                return
            }

            val temp = File(destination.getPath() + ".tmp")

            try {
                val parent = destination.parentFile
                if (parent != null) {
                    parent.mkdirs() // create dirs tree
                }

                FileOutputStream(temp).use { out ->
                    out.write(content.toByteArray(Charset.forName("UTF8")))
                    // On the disk before the rename: else a power cut can keep the rename and lose the contents, e.g. of the accounts
                    out.fd.sync()
                }

                if (!temp.renameTo(destination)) {
                    Log.e(TAG, String.format("Can't rename %s to %s", temp.absolutePath, destination.absolutePath))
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

        @JvmStatic
        private fun syncDir(dir: File?) {
            if (dir == null) {
                return
            }

            var fd: FileDescriptor? = null

            try {
                val opened = Os.open(dir.getPath(), OsConstants.O_RDONLY, 0)
                fd = opened
                Os.fsync(opened)
            } catch (e: Exception) { // ErrnoException, or none in a unit test
                Log.e(TAG, String.format("Can't sync %s: %s", dir.getPath(), e.message))
            } finally {
                val currentFd = fd
                if (currentFd != null) {
                    try {
                        Os.close(currentFd)
                    } catch (e: Exception) {
                        Log.e(TAG, String.format("Can't close %s: %s", dir.getPath(), e.message))
                    }
                }
            }
        }

        @JvmStatic
        fun toString(`in`: InputStream): String? {
            try {
                val bufsize = 8196
                val cbuf = CharArray(bufsize)
                val buf = StringBuilder(bufsize)
                val reader = InputStreamReader(`in`, "UTF-8")

                var readBytes = reader.read(cbuf, 0, bufsize)
                while (readBytes != -1) {
                    buf.append(cbuf, 0, readBytes)
                    readBytes = reader.read(cbuf, 0, bufsize)
                }

                return buf.toString()
            } catch (e: IOException) {
                e.printStackTrace()
                Log.e(TAG, e.message ?: e.toString())
            }

            return null
        }

        @JvmStatic
        fun toStream(content: String?): InputStream? {
            if (content == null) {
                return null
            }

            return ByteArrayInputStream(content.toByteArray(Charset.forName("UTF8")))
        }

        @JvmStatic
        fun closeStream(fos: Closeable?) {
            try {
                if (fos != null) {
                    fos.close()
                }
            } catch (e: IOException) {
                e.printStackTrace()
            }
        }

        // NOTE: Android 7.0 fix
        @JvmStatic
        fun getFileUri(context: Context?, filePath: String?): Uri? {
            // If your targetSdkVersion is 24 (Android 7.0) or higher, we have to use FileProvider class
            // https://stackoverflow.com/questions/38200282/android-os-fileuriexposedexception-file-storage-emulated-0-test-txt-exposed
            if (VERSION.SDK_INT >= 24) {
                try {
                    return FileProvider.getUriForFile(
                        context!!,
                        context.getApplicationContext().getPackageName() + ".update_provider",
                        File(filePath!!)
                    )
                } catch (e: IllegalArgumentException) {
                    // Failed to find configured root that contains /storage/emulated/0/Android/data/com.campsite1191.cove.smarttubetv.beta/cache/update.apk
                    return null
                }
            } else {
                return Uri.fromFile(setReadable(File(filePath!!)))
            }
        }

        @JvmStatic
        @SuppressLint("SetWorldReadable")
        private fun setReadable(file: File): File {
            // Fix for Android 4 if install from the internal storage
            // E.g. file:///data/data/<your.app>/cache/update.apk
            file.setReadable(true, false)
            return file
        }

        @JvmStatic
        fun getFileUri(context: Context?, filePath: File?): Uri? {
            if (filePath == null) {
                return null
            }

            return getFileUri(context, filePath.getAbsolutePath())
        }

        @JvmStatic
        fun appendStream(first: InputStream?, second: InputStream?): InputStream? {
            if (first == null && second == null) {
                return null
            }

            if (first == null) {
                return second
            }

            if (second == null) {
                return first
            }

            return SequenceInputStream(first, second)
        }

        /**
         * Can read and write the media
         */
        @JvmStatic
        fun isExternalStorageWritable(): Boolean {
            val state = Environment.getExternalStorageState()
            return Environment.MEDIA_MOUNTED == state
        }

        /**
         * Can at least read the media
         */
        @JvmStatic
        fun isExternalStorageReadable(): Boolean {
            val state = Environment.getExternalStorageState()
            return isExternalStorageWritable() || Environment.MEDIA_MOUNTED_READ_ONLY == state
        }

        @JvmStatic
        fun isFileExists(path: String?): Boolean {
            if (path == null) {
                return false
            }

            return File(path).exists()
        }

        @JvmStatic
        fun isFileExists(path: File?): Boolean {
            if (path == null) {
                return false
            }

            return path.exists()
        }

        @JvmStatic
        fun ensureFileExists(file: File?) {
            if (file == null) {
                return
            }

            try {
                if (!file.exists()) {
                    if (file.isDirectory) {
                        file.mkdirs()
                    } else {
                        file.parentFile!!.mkdirs()
                    }

                    file.createNewFile()
                }
            } catch (e: IOException) {
                Log.d(TAG, "ensureFileExists: " + e.message)
                e.printStackTrace()
            }
        }

        /**
         * Test that file is created within specified time period
         */
        @JvmStatic
        fun isFreshFile(path: String?, freshTimeMS: Int): Boolean {
            if (path == null) {
                return false
            }

            val file = File(path)

            if (!file.exists()) {
                return false
            }

            val fileSizeKB = (file.length() / 1024).toString().toInt()

            if (fileSizeKB < 1_000) { // 1MB
                return false
            }

            return System.currentTimeMillis() - file.lastModified() < freshTimeMS.toLong()
        }

        @JvmStatic
        fun getFileContents(source: File?): String? {
            // Read whole and decoded once, rather than char by char through a small buffer: big files are read at startup
            val bytes = getFileBytes(source)

            return bytes?.let { String(it, Charset.forName("UTF-8")) }
        }

        /**
         * The file whole, not decoded
         */
        @JvmStatic
        fun getFileBytes(source: File?): ByteArray? {
            if (source == null) {
                return null
            }

            val file = source
            if (!file.exists()) {
                return null
            }

            try {
                FileInputStream(file).use { input ->
                    // Straight into an array of the file's size, no copies: big files are read at startup
                    val bytes = ByteArray(Math.min(file.length(), (Int.MAX_VALUE - 8).toLong()).toInt())
                    var length = 0

                    while (length < bytes.size) {
                        val read = input.read(bytes, length, bytes.size - length)
                        if (read == -1) {
                            break
                        }
                        length += read
                    }

                    if (length < bytes.size) {
                        return Arrays.copyOf(bytes, length) // shorter than it was
                    }

                    val buffer = ByteArray(64 * 1024)
                    var read = input.read(buffer)

                    if (read == -1) {
                        return bytes
                    }

                    // Longer than it was
                    val out = ByteArrayOutputStream(length + read)
                    out.write(bytes, 0, length)

                    do {
                        out.write(buffer, 0, read)
                        read = input.read(buffer)
                    } while (read != -1)

                    return out.toByteArray()
                }
            } catch (e: FileNotFoundException) {
                Log.e(TAG, String.format("File not found: %s", file.absolutePath))
            } catch (e: IOException) {
                e.printStackTrace()
                Log.e(TAG, e.message ?: e.toString())
            }

            return null
        }

        /**
         * Gets size in bytes!
         */
        @JvmStatic
        fun getDirSize(dir: File?): Long {
            if (dir == null) {
                return 0L
            }

            val files = dir.listFiles()

            if (files == null) {
                return 0L
            }

            var size = 0L
            for (file in files) {
                if (file != null && file.isDirectory) {
                    size += getDirSize(file)
                } else if (file != null && file.isFile) {
                    size += file.length()
                }
            }
            return size
        }
    }
}
