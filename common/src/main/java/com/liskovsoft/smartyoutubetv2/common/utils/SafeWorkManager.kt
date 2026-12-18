package com.liskovsoft.smartyoutubetv2.common.utils

import android.content.Context
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.os.UserManagerCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager

/**
 * Safe replacement for [WorkManager] with the same `getInstance(context)` API.<br></br>
 * WorkManager is optional for the app (backups, keep-alive).<br></br>
 * On some devices (e.g. Android 9 TV boxes) it throws `IllegalStateException: Cannot initialize WorkManager in direct boot mode`.<br></br>
 * Never let it kill the process: all calls become no-op when WorkManager is unavailable.<br></br>
 * Any other failure (e.g. misconfiguration) is rethrown.
 */
class SafeWorkManager private constructor(private val mDelegate: WorkManager?) {
    fun enqueueUniquePeriodicWork(
        uniqueWorkName: String,
        policy: ExistingPeriodicWorkPolicy,
        request: PeriodicWorkRequest
    ) {
        mDelegate?.enqueueUniquePeriodicWork(uniqueWorkName, policy, request)
    }

    fun enqueueUniqueWork(
        uniqueWorkName: String,
        policy: ExistingWorkPolicy,
        request: OneTimeWorkRequest
    ) {
        mDelegate?.enqueueUniqueWork(uniqueWorkName, policy, request)
    }

    fun cancelUniqueWork(uniqueWorkName: String) {
        mDelegate?.cancelUniqueWork(uniqueWorkName)
    }

    companion object {
        private const val TAG = "SafeWorkManager"

        @JvmStatic
        fun getInstance(context: Context?): SafeWorkManager {
            if (context == null) {
                return SafeWorkManager(null)
            }

            val appContext = context.applicationContext

            return try {
                SafeWorkManager(WorkManager.getInstance(appContext))
            } catch (e: IllegalStateException) {
                if (!isDirectBootError(e)) {
                    // E.g. 'WorkManager is not initialized properly' (Application isn't a Configuration.Provider).
                    // That's a bug in the app, not a device quirk. Don't hide it.
                    throw e
                }

                // The diagnostics help to find out why some devices end up here (real direct boot or not)
                Log.e(
                    TAG,
                    String.format(
                        "WorkManager is unavailable on this device: %s (deviceProtectedStorage=%s, userUnlocked=%s)",
                        e.message,
                        ContextCompat.isDeviceProtectedStorage(appContext),
                        UserManagerCompat.isUserUnlocked(appContext)
                    )
                )
                SafeWorkManager(null)
            }
        }

        private fun isDirectBootError(e: IllegalStateException): Boolean {
            val message = e.message
            return message != null && message.contains("direct boot")
        }
    }
}
