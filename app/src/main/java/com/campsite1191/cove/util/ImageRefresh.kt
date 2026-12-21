package com.campsite1191.cove.util

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import androidx.annotation.Nullable
import coil3.decode.DataSource
import coil3.disk.DiskCache
import coil3.imageLoader
import com.campsite1191.cove.util.okhttp.OkHttpCommons
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.nio.charset.Charset
import java.util.Collections
import java.util.HashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Checks that an image of Coil's caches is still the one at its url, as a browser does: one that changed there (e.g. a thumbnail its
 * uploader replaced, a live stream's) is downloaded again and replaces it, one that didn't stays. Checked when it's shown and the time
 * the server gave it is over (its max-age: 2 h for a thumbnail, a day for an avatar).<br></br>
 * By the url's ETag, of a HEAD request. Coil's fetcher doesn't hand out the headers of its download: a HEAD notes the ETag right after
 * it. An image cached without one (before this, or that HEAD failed) is downloaded again, as it can't be told. One whose server gives
 * none stays as it is.<br></br>
 * A changed image is downloaded under a version of its own (see [getVersion]), and shown once it's in: a failed download leaves the
 * cached one. The old one leaves Coil's disk cache by itself, as the least used.<br></br>
 * Its notes are in Coil's disk cache too, an entry per url, kept and dropped with the images.
 */
class ImageRefresh private constructor() {
    /**
     * What's known of the cached image of a url: its version (the key it has), its ETag, and when it's to be checked again
     */
    private class Entry(val version: Long, val etag: String, val freshUntil: Long)

    private class Result(val isChanged: Boolean, val freshUntil: Long)

    private class Head(@Nullable val etag: String?, val freshUntil: Long)

    companion object {
        private const val TAG = "ImageRefresh"
        private val CHARSET: Charset = Charsets.UTF_8
        private const val VERSIONS_NAME = "image_refresh_versions"

        /**
         * The extra of a load's memory cache key that holds its version: one that changed at its url is a new entry
         */
        const val VERSION_KEY = "image_refresh_version"

        // The urls whose image changed, most never do: the ones that changed longest ago are dropped past it (see #setVersion)
        private const val MAX_VERSIONS = 1000

        // No max-age: as a thumbnail's
        private val DEFAULT_FRESH_MS = TimeUnit.HOURS.toMillis(2)

        // A check that failed (no network, the server's error): not again right away
        private val RETRY_MS = TimeUnit.MINUTES.toMillis(10)
        private const val TIMEOUT_MS = 10_000L
        private val sHandler = Handler(Looper.getMainLooper())
        private val sExecutor: ExecutorService = Executors.newFixedThreadPool(2) { runnable ->
            val thread = Thread({
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                runnable.run()
            }, TAG)
            thread.isDaemon = true
            thread
        }

        // Main thread only: when each url is to be checked again, and the ones being checked, with what to run when they changed
        private val sFreshUntil: MutableMap<String, Long> = HashMap()
        private val sPending: MutableMap<String, MutableList<Runnable>> = HashMap()

        @Volatile
        private var sDiskCache: DiskCache? = null

        @Volatile
        private var sVersions: SharedPreferences? = null

        @Volatile
        private var sClient: OkHttpClient? = null

        /**
         * The versions start loading, on a thread of their own (SharedPreferences'): the first card doesn't wait for them on the main
         * one. The image disk cache is the one of the app: none, so no checks (see MainApplication#newImageLoader).
         */
        @JvmStatic
        fun init(context: Context) {
            sDiskCache = context.imageLoader.diskCache
            getVersions(context)
        }

        /**
         * The version of the url's image: 0 till it changed, a new one each time it did. Every load of an image that's checked has it
         * in its memory cache key ([VERSION_KEY]), and tells it when it's shown ([onShown]).
         */
        @JvmStatic
        fun getVersion(context: Context, @Nullable url: String?): Long {
            return if (url != null) getVersions(context).getLong(url, 0) else 0
        }

        /**
         * The memory cache key extra of a version: a changed image is a new entry
         */
        @JvmStatic
        fun getVersionKey(version: Long): String {
            return version.toString()
        }

        /**
         * The disk cache key of a version of an image: the plain one for the first
         */
        @JvmStatic
        fun getDiskCacheKey(url: String, version: Long): String {
            return "image_refresh_image:$version:$url"
        }

        /**
         * An image loaded with its version is shown (a listener's onSuccess). Just downloaded: its ETag is noted. From the caches:
         * checked when its time is over, and onChanged run when it changed and its new one is in: the load is to be done again, it has
         * the new version. Main thread.
         */
        @JvmStatic
        fun onShown(context: Context, @Nullable model: Any?, version: Long, dataSource: DataSource, onChanged: Runnable) {
            // In memory: nothing to check, the image is the one that was loaded
            if (model !is String || !model.startsWith("http") || dataSource == DataSource.MEMORY_CACHE || dataSource == DataSource.MEMORY) {
                return
            }

            val url = model
            val appContext = context.applicationContext

            // Changed while this one loaded (e.g. the same thumbnail on another card): its new one is in already. Posted: no load can
            // start in Coil's callback.
            if (version != getVersions(appContext).getLong(url, 0)) {
                sHandler.post(onChanged)
                return
            }

            val freshUntil = sFreshUntil[url]

            if (freshUntil != null && freshUntil > System.currentTimeMillis()) {
                return
            }

            var pending = sPending[url]

            // Its check runs (e.g. the same thumbnail on another card): told too
            if (pending != null) {
                pending.add(onChanged)
                return
            }

            pending = ArrayList()
            pending.add(onChanged)
            sPending[url] = pending

            val isDownloaded = dataSource == DataSource.NETWORK

            sExecutor.execute {
                val result: Result = try {
                    if (isDownloaded) note(url, version) else check(appContext, url, version)
                } catch (e: RuntimeException) { // e.g. a vendor's SecurityException: as a failed check
                    Log.e(TAG, String.format("Check of %s failed: %s", url, e))
                    Result(false, System.currentTimeMillis() + RETRY_MS)
                }

                sHandler.post { onResult(url, result) }
            }
        }

        private fun onResult(url: String, result: Result) {
            sFreshUntil[url] = result.freshUntil
            val pending = sPending.remove(url)

            if (result.isChanged && pending != null) {
                for (onChanged in pending) {
                    onChanged.run()
                }
            }
        }

        /**
         * Just downloaded: the ETag it has
         */
        private fun note(url: String, version: Long): Result {
            if (sDiskCache == null) {
                return Result(false, Long.MAX_VALUE)
            }

            val head = head(url) ?: return Result(false, System.currentTimeMillis() + RETRY_MS)

            if (head.etag != null) {
                writeEntry(url, Entry(version, head.etag, head.freshUntil))
            }

            return Result(false, head.freshUntil)
        }

        private fun check(context: Context, url: String, version: Long): Result {
            val now = System.currentTimeMillis()

            if (sDiskCache == null) {
                return Result(false, Long.MAX_VALUE)
            }

            val entry = readEntry(url)
            // Of the image shown: a version dropped (see #setVersion) has the plain key again, and its image isn't known
            val known = entry?.takeIf { it.version == version }

            // Checked in an earlier run of the app
            if (known != null && known.freshUntil > now) {
                return Result(false, known.freshUntil)
            }

            val head = head(url) ?: return Result(false, now + RETRY_MS)

            // Can't be told: the cached one stays
            if (head.etag == null) {
                return Result(false, head.freshUntil)
            }

            if (known != null && head.etag == known.etag) {
                writeEntry(url, Entry(version, head.etag, head.freshUntil))
                return Result(false, head.freshUntil)
            }

            // Changed, or not known: downloaded again, as a new version
            val newVersion = Math.max(now, version + 1)

            if (!download(url, newVersion)) {
                return Result(false, now + RETRY_MS)
            }

            Log.d(TAG, String.format("Changed: %s (%s, was %s)", url, head.etag, if (known != null) known.etag else "not known"))

            // The entry first: a version without its entry isn't known
            writeEntry(url, Entry(newVersion, head.etag, head.freshUntil))
            setVersion(context, url, newVersion)

            return Result(true, head.freshUntil)
        }

        /**
         * Its ETag and how long it's fresh. No ETag when it can't be told by it: the server gives none (e.g. another one than YouTube's),
         * or an error (e.g. 404, a thumbnail removed). Null when it couldn't be asked (e.g. no network): asked again sooner.
         */
        @Nullable
        private fun head(url: String): Head? {
            val request = Request.Builder().url(url).head().build()

            try {
                getClient().newCall(request).execute().use { response ->
                    val maxAgeSec = response.cacheControl.maxAgeSeconds
                    val freshMs = if (maxAgeSec > 0) TimeUnit.SECONDS.toMillis(maxAgeSec.toLong()) else DEFAULT_FRESH_MS

                    return Head(if (response.isSuccessful) response.header("ETag") else null, System.currentTimeMillis() + freshMs)
                }
            } catch (e: IOException) { // e.g. no network, a url OkHttp doesn't take
                Log.e(TAG, String.format("HEAD of %s failed: %s", url, e))
                return null
            } catch (e: IllegalArgumentException) { // e.g. no network, a url OkHttp doesn't take
                Log.e(TAG, String.format("HEAD of %s failed: %s", url, e))
                return null
            }
        }

        /**
         * Into Coil's disk cache, under the new version: the card's load of it reads it from there (see [getDiskCacheKey])
         */
        private fun download(url: String, version: Long): Boolean {
            val diskCache = sDiskCache ?: return false
            val request = Request.Builder().url(url).build()

            try {
                getClient().newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return false
                    }

                    val body = response.body ?: return false
                    val editor = diskCache.openEditor(getDiskCacheKey(url, version)) ?: return false

                    try {
                        diskCache.fileSystem.write(editor.data) {
                            write(body.byteStream().readBytes())
                        }
                        editor.commit()
                        return true
                    } catch (e: IOException) {
                        Log.e(TAG, String.format("Download of %s failed: %s", url, e))
                        editor.abort()
                        return false
                    }
                }
            } catch (e: IOException) {
                Log.e(TAG, String.format("Download of %s failed: %s", url, e))
                return false
            }
        }

        /**
         * The one that changed longest ago dropped past the max: its old image most likely left the cache already, and one still there is
         * downloaded again when checked
         */
        private fun setVersion(context: Context, url: String, version: Long) {
            val versions = getVersions(context)
            val editor = versions.edit().putLong(url, version)
            val all = versions.all

            if (all.size >= MAX_VERSIONS) {
                val oldest: MutableList<Map.Entry<String, *>> = ArrayList(all.entries)
                Collections.sort(oldest) { a, b -> java.lang.Long.compare(toLong(a.value), toLong(b.value)) }

                for (i in 0 until oldest.size - MAX_VERSIONS / 2) {
                    editor.remove(oldest[i].key)
                }
            }

            editor.apply()
        }

        private fun toLong(value: Any?): Long {
            return if (value is Long) value else 0
        }

        private fun getVersions(context: Context): SharedPreferences {
            return sVersions
                ?: context.applicationContext.getSharedPreferences(VERSIONS_NAME, Context.MODE_PRIVATE).also { sVersions = it }
        }

        private fun getClient(): OkHttpClient {
            return sClient ?: synchronized(ImageRefresh::class.java) {
                sClient ?: OkHttpClient.Builder()
                    .connectTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
                    .readTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
                    // The app's proxy, when it's on: these downloads go through it too
                    .also { OkHttpCommons.setupProxy(it) }
                    .build()
                    .also { sClient = it }
            }
        }

        private fun entryKey(url: String): String {
            return "image_refresh:$url"
        }

        @Nullable
        private fun readEntry(url: String): Entry? {
            val diskCache = sDiskCache ?: return null
            val snapshot = diskCache.openSnapshot(entryKey(url)) ?: return null

            try {
                val lines = diskCache.fileSystem.read(snapshot.data) { readUtf8() }.split("\n")
                val version = java.lang.Long.parseLong(lines[0])
                val etag = lines[1]
                val freshUntil = java.lang.Long.parseLong(lines[2])

                return if (etag.isNotEmpty()) Entry(version, etag, freshUntil) else null
            } catch (e: IOException) { // e.g. cut short: as none
                return null
            } catch (e: NumberFormatException) { // e.g. cut short: as none
                return null
            } catch (e: IndexOutOfBoundsException) { // e.g. cut short: as none
                return null
            } finally {
                snapshot.close()
            }
        }

        /**
         * In place of the one it has: the disk cache doesn't write over an entry
         */
        private fun writeEntry(url: String, entry: Entry) {
            val diskCache = sDiskCache ?: return
            val key = entryKey(url)
            diskCache.remove(key)
            val editor = diskCache.openEditor(key) ?: return

            try {
                diskCache.fileSystem.write(editor.data) {
                    writeUtf8("${entry.version}\n${entry.etag}\n${entry.freshUntil}\n")
                }
                editor.commit()
            } catch (e: IOException) {
                editor.abort()
            }
        }
    }
}
