package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import androidx.annotation.Nullable
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.sharedutils.helpers.FileHelpers
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataSaverBase
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException

/**
 * Settings → Debugging. The same for every account.<br></br>
 * Synchronized: read and numbered on the main thread when a failure is recorded, and in the background when the report is built.
 */
class DebuggingData private constructor(context: Context) : DataSaverBase(context, true) {
    // A value not set yet before one that is gets saved as "null", which reads back as false, not as the default (see
    // DataSaverBase#checkCapacity): every flag here is off by default

    /**
     * The bug button in the player shows where the time of the video's start went, with its stats (see VideoStartController)
     */
    @Synchronized
    fun isStartGraphShown(): Boolean = getBoolean(START_GRAPH, false)

    @Synchronized
    fun setStartGraphShown(show: Boolean) {
        setBoolean(START_GRAPH, show)
    }

    /**
     * The submitted player failures have their video IDs. They're always recorded on the device.
     */
    @Synchronized
    fun isVideoIdsIncluded(): Boolean = !getBoolean(VIDEO_IDS_EXCLUDED, false)

    @Synchronized
    fun setVideoIdsIncluded(include: Boolean) {
        setBoolean(VIDEO_IDS_EXCLUDED, !include)
    }

    /**
     * The time of the newest player failure submitted, 0 when none was
     */
    @Synchronized
    fun getLastSubmittedFailureTs(): Long = Helpers.parseLong(getString(LAST_SUBMITTED_FAILURE_TS, null), 0L)

    /**
     * The time of the newest video start submitted, 0 when none was
     */
    @Synchronized
    fun getLastSubmittedStartTs(): Long = Helpers.parseLong(getString(LAST_SUBMITTED_START_TS, null), 0L)

    /**
     * The time of the newest YouTube Data API request submitted (see DataApiCallLog), 0 when none was
     */
    @Synchronized
    fun getLastSubmittedDataApiCallTs(): Long = Helpers.parseLong(getString(LAST_SUBMITTED_DATA_API_CALL_TS, null), 0L)

    @Synchronized
    fun setLastSubmittedDataApiCallTs(ts: Long) {
        setString(LAST_SUBMITTED_DATA_API_CALL_TS, ts.toString())
    }

    /**
     * The ID the server gave the last submission, null when there was none
     */
    @Nullable
    @Synchronized
    fun getLastSubmissionId(): String? = getString(LAST_SUBMISSION_ID, null)

    @Synchronized
    fun getLastSubmissionTime(): Long = Helpers.parseLong(getString(LAST_SUBMISSION_TIME, null), 0L)

    @Synchronized
    fun setLastSubmission(id: String?, newestFailureTs: Long, newestStartTs: Long, time: Long) {
        setString(LAST_SUBMITTED_FAILURE_TS, newestFailureTs.toString())
        setString(LAST_SUBMITTED_START_TS, newestStartTs.toString())
        setString(LAST_SUBMISSION_ID, id)
        setString(LAST_SUBMISSION_TIME, time.toString())
    }

    /**
     * Of the newest app exit recorded (see AppExits), 0 when none was
     */
    @Synchronized
    fun getLastAppExitTs(): Long = Helpers.parseLong(getString(LAST_APP_EXIT_TS, null), 0L)

    @Synchronized
    fun setLastAppExitTs(ts: Long) {
        setString(LAST_APP_EXIT_TS, ts.toString())
    }

    /**
     * A backup was restored over this install's data (see BackupAndRestoreManager#restoreData): its settings are taken, its history
     * of submissions isn't. That was the other install's: XF9KYTK1, a tablet, named YNM4W0VE, a TV box's, as its previous
     * submission, and the newest failure, start and app exit the box had submitted or recorded would have kept this one's older ones
     * from ever being sent (a clock that was ahead). Called on the instance loaded before the restore, whose values are this
     * install's. Written to the file restored, which is read when the app starts again: a save of the values in memory is skipped
     * when they're the ones it saved last, whatever the restore put in the file.
     */
    @Synchronized
    fun onBackupRestored(context: Context) {
        val file = getFile(context)
        val restored = Helpers.splitData(FileHelpers.getFileContents(file))

        // None restored: this install's file stayed as it was
        if (restored == null) {
            return
        }

        val values: MutableList<Any?> = ArrayList()
        values.addAll(restored)

        for (index in HISTORY) {
            while (values.size <= index) {
                values.add(null)
            }

            values[index] = getString(index, null)
        }

        FileHelpers.stringToFileAtomic(Helpers.mergeData(*values.toTypedArray()), file)
    }

    /**
     * Of the account in use, see [.getAccountNumber]
     */
    fun getAccountNumber(): Int = getAccountNumber(MediaServiceManager.instance().getSelectedAccount())

    /**
     * Tells the accounts apart without naming them: 1, 2, 3… in the order this device first saw them, 0 when signed out.
     * Only a hash of the account's profile name is kept, to know it again.
     */
    @Synchronized
    fun getAccountNumber(@Nullable account: Account?): Int {
        val profileName = account?.profileName ?: return 0

        val key = hash(profileName)
        val keys = getAccountKeys()
        var index = keys.indexOf(key)

        if (index == -1) {
            keys.add(key)
            setString(ACCOUNT_KEYS, Helpers.join(KEYS_DELIM, *keys.map { it as CharSequence? }.toTypedArray()))
            index = keys.size - 1
        }

        return index + 1
    }

    private fun getAccountKeys(): MutableList<String> {
        val keys = getString(ACCOUNT_KEYS, null)

        return if (keys.isNullOrEmpty()) ArrayList() else ArrayList(keys.split(KEYS_DELIM))
    }

    companion object {
        private const val ACCOUNT_KEYS = 0

        /**
         * Video IDs are included by default: it's kept as excluded
         */
        private const val VIDEO_IDS_EXCLUDED = 1
        private const val LAST_SUBMITTED_FAILURE_TS = 3
        private const val LAST_SUBMISSION_ID = 4
        private const val LAST_SUBMISSION_TIME = 5
        private const val LAST_APP_EXIT_TS = 6
        private const val START_GRAPH = 7
        private const val LAST_SUBMITTED_START_TS = 8
        private const val LAST_SUBMITTED_DATA_API_CALL_TS = 9

        /**
         * This install's history of submissions: never another install's (see #onBackupRestored)
         */
        private val HISTORY = intArrayOf(
            LAST_SUBMITTED_FAILURE_TS, LAST_SUBMISSION_ID, LAST_SUBMISSION_TIME, LAST_APP_EXIT_TS,
            LAST_SUBMITTED_START_TS, LAST_SUBMITTED_DATA_API_CALL_TS
        )
        private const val KEYS_DELIM = ","

        private var instance: DebuggingData? = null

        @JvmStatic
        @Synchronized
        fun instance(context: Context?): DebuggingData =
            instance ?: DebuggingData(checkNotNull(context)).also { instance = it }

        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }

        /**
         * Where AppPrefs keeps the values (see SharedPreferencesBase#getData), read as the file is: the prefs migrate a missing one. In the
         * prefs' own files dir, by their context: the one they read the values from when the app starts again.
         */
        private fun getFile(context: Context): File {
            val dataKey = DebuggingData::class.java.simpleName
            val prefs = AppPrefs.instance(context)

            return File(FileHelpers.getFilesDir(prefs.context), prefs.getPrefsDir() + "/" + dataKey)
        }

        /**
         * The first 64 bits of SHA-256, in hex: enough to tell a device's few accounts apart
         */
        private fun hash(profileName: String): String {
            try {
                val digest = MessageDigest.getInstance("SHA-256").digest(profileName.toByteArray(StandardCharsets.UTF_8))
                val result = StringBuilder()

                for (i in 0 until 8) {
                    result.append(Character.forDigit((digest[i].toInt() shr 4) and 0xF, 16))
                        .append(Character.forDigit(digest[i].toInt() and 0xF, 16))
                }

                return result.toString()
            } catch (e: NoSuchAlgorithmException) {
                throw IllegalStateException(e) // every Android has SHA-256
            }
        }
    }
}
