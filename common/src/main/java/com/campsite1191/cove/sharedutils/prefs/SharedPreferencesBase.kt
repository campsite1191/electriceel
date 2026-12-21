package com.campsite1191.cove.sharedutils.prefs

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.preference.PreferenceManager
import com.campsite1191.cove.sharedutils.helpers.FileHelpers
import java.io.File

open class SharedPreferencesBase(
    context: Context?,
    prefName: String?,
    defValResId: Int,
    limitMaxSize: Boolean
) {
    private val mPrefs: SharedPreferences
    private var mContext: Context? = null
    // Guarded by itself: some data is written off the main thread
    private val mDataHashes: MutableMap<String?, Int> = HashMap()

    init {
        if (limitMaxSize) {
            this.limitMaxSize(context, prefName)
        }

        setContext(context)

        if (prefName != null) {
            mPrefs = context!!.getSharedPreferences(prefName, Context.MODE_PRIVATE)
        } else {
            val ctx = context!!
            ctx.getPackageName() + "_preferences"
            mPrefs = PreferenceManager.getDefaultSharedPreferences(ctx)
        }

        // XML preference defaults are not supported for custom-named SharedPreferences. Use explicit code-based initialization instead.
        //if (defValResId != -1) {
        //    try {
        //        PreferenceManager.setDefaultValues(context, prefName, Context.MODE_PRIVATE, defValResId, true);
        //    } catch (NoSuchMethodError e) {
        //        // NoSuchMethodError: No interface method putBoolean in class SharedPreferences$Editor (Android 7.0)
        //        e.printStackTrace();
        //    }
        //}
    }

    constructor(context: Context?, prefName: String?) : this(context, prefName, -1, false)

    constructor(context: Context?, prefName: String?, limitMaxSize: Boolean) : this(context, prefName, -1, limitMaxSize)

    constructor(context: Context?, prefName: String?, defValResId: Int) : this(context, prefName, defValResId, false)

    constructor(context: Context?) : this(context, null, -1, false)

    constructor(context: Context?, defValResId: Int) : this(context, null, defValResId, false)

    /**
     * Delete prefs which size exceeds a limit to prevent unconditional behavior
     */
    private fun limitMaxSize(context: Context?, prefName: String?) {
        val sharedPrefs = File(context!!.getApplicationInfo().dataDir, "shared_prefs/$prefName.xml")

        if (sharedPrefs.exists() && sharedPrefs.isFile) {
            val sizeMB = sharedPrefs.length() / 1024 / 1024

            if (sizeMB > PREF_MAX_SIZE_MB) {
                Log.e(TAG, "Shared preference max size exceeded. Deleting...")
                sharedPrefs.delete()
            }
        }
    }

    open val context: Context?
        get() = mContext

    private fun setContext(context: Context?) {
        if (context != null) {
            mContext = context.getApplicationContext()
        }
    }

    open fun putLong(key: String?, `val`: Long) {
        mPrefs.edit()
            .putLong(key, `val`)
            .apply()
    }

    open fun getLong(key: String?, defVal: Long): Long {
        return mPrefs.getLong(key, defVal)
    }

    open fun putInt(key: String?, `val`: Int) {
        mPrefs.edit()
            .putInt(key, `val`)
            .apply()
    }

    open fun getInt(key: String?, defVal: Int): Int {
        return mPrefs.getInt(key, defVal)
    }

    open fun putBoolean(key: String?, `val`: Boolean) {
        mPrefs.edit()
            .putBoolean(key, `val`)
            .apply()
    }

    open fun getBoolean(key: String?, defVal: Boolean): Boolean {
        return mPrefs.getBoolean(key, defVal)
    }

    open fun putString(key: String?, `val`: String?) {
        mPrefs.edit()
            .putString(key, `val`)
            .apply()
    }

    open fun getString(key: String?, defVal: String?): String? {
        return mPrefs.getString(key, defVal)
    }

    open fun clear() {
        mPrefs.edit()
            .clear()
            .apply()
    }

    protected open fun getPrefsDir(): String? {
        return null
    }

    /**
     * Runs the saves on the caller's thread, and writes the data they set (see setData) on another, each file's newest once: a write
     * waits for the disk (the file is synced, see FileHelpers.stringToFileAtomic), and on a box with slow storage the main thread waited
     * for one till the app was called not responding (electriceel W1PJ6SBR #23, the player's settings saved: an ANR). Till it's written,
     * the data is read as set (see getData). Before the files are read or written other than through these, see awaitWrites.
     */
    fun getData(key: String?): String? {
        // Don't sync hash here. Hashes won't match.
        val source = getStorageFile(key)
        // Set, and still to be written (see writeInBackground)
        var data = BackgroundDataWrites.getPending(source)

        if (data == null) {
            data = FileHelpers.getFileContents(source)
        }

        // Migrate to plain files
        if (data == null) {
            data = getString(key, null)
            putString(key, null)
            setData(key, data)
        }

        return data
    }

    /**
     * The data as it's stored, not decoded: big data can be decoded in parts, at once
     */
    fun getDataBytes(key: String?): ByteArray? {
        val source = getStorageFile(key)
        // Set, and still to be written (see writeInBackground)
        val pending = BackgroundDataWrites.getPending(source)

        if (pending != null) {
            return pending.toByteArray(Charsets.UTF_8)
        }

        val bytes = FileHelpers.getFileBytes(source)

        if (bytes == null) {
            val data = getData(key) // moves the data from the prefs to a file, as there's none yet

            return data?.toByteArray(Charsets.UTF_8)
        }

        return bytes
    }

    fun setData(key: String?, data: String?) {
        if (checkData(key, data)) {
            val destination = getStorageFile(key)

            if (sIsWritingInBackground.get() == true) {
                BackgroundDataWrites.writeLater(destination, data)
            } else {
                // Some data is written off the main thread, and the app can finish before such a write does
                BackgroundDataWrites.writeNow(destination, data)
            }
        }
    }

    /**
     * Data set that isn't on the disk yet (see writeInBackground), not empty: one of a new key has no file before it's written
     */
    fun hasPendingData(key: String?): Boolean {
        val pending = BackgroundDataWrites.getPending(getStorageFile(key))

        return pending != null && pending.isNotEmpty()
    }

    private fun getStorageFile(key: String?): File? {
        val prefsDir = getPrefsDir()

        if (prefsDir == null) {
            throw IllegalStateException("$TAG: getPrefsDir() cannot be null. Probably, you forgot to override it.")
        }

        if (key == null) {
            return null
        }

        return File(FileHelpers.getFilesDir(context), "$prefsDir/$key")
    }

    /**
     * Check that the data has been modified.
     */
    private fun checkData(key: String?, data: String?): Boolean {
        // Outside the lock: a big string takes a while to hash
        val newHashCode = data?.hashCode() ?: -1

        synchronized(mDataHashes) {
            val oldHashCode = mDataHashes[key]

            if (oldHashCode != null && oldHashCode == newHashCode) {
                return false
            }

            mDataHashes[key] = newHashCode
        }

        return true
    }

    companion object {
        private val TAG = SharedPreferencesBase::class.java.simpleName
        private const val PREF_MAX_SIZE_MB = 5L
        /**
         * The data set on this thread is written on another (see writeInBackground)
         */
        private val sIsWritingInBackground = ThreadLocal<Boolean?>()

        /**
         * Runs the saves on the caller's thread, and writes the data they set (see setData) on another, each file's newest once: a write
         * waits for the disk (the file is synced, see FileHelpers.stringToFileAtomic), and on a box with slow storage the main thread waited
         * for one till the app was called not responding (electriceel W1PJ6SBR #23, the player's settings saved: an ANR). Till it's written,
         * the data is read as set (see getData). Before the files are read or written other than through these, see awaitWrites.
         */
        @JvmStatic
        fun writeInBackground(saves: Runnable?) {
            val wasWritingInBackground = sIsWritingInBackground.get()
            sIsWritingInBackground.set(true)

            try {
                saves!!.run()
            } finally {
                sIsWritingInBackground.set(wasWritingInBackground)
            }
        }

        /**
         * Waits till the data set inside writeInBackground is on the disk: before the files are read as files (e.g. by a sync, or copied),
         * or replaced (e.g. by a restore), which a write landing after would undo
         */
        @JvmStatic
        fun awaitWrites() {
            BackgroundDataWrites.await(Long.MAX_VALUE)
        }
    }
}
