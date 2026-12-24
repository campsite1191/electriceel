package com.campsite1191.cove.util.helpers

import android.Manifest
import android.annotation.TargetApi
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat

@androidx.annotation.RequiresApi(16)
open class PermissionHelpers {
    companion object {
        // Storage Permissions
        private val PERMISSIONS_STORAGE = arrayOf(
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
            Manifest.permission.READ_EXTERNAL_STORAGE
        )

        // Mic Permissions
        const val REQUEST_MIC = 113
        private val PERMISSIONS_MIC = arrayOf(
            Manifest.permission.RECORD_AUDIO
        )

        fun verifyMicPermissions(context: Context?) {
            requestPermissions(context, PERMISSIONS_MIC, REQUEST_MIC)
        }

        /**
         * Only check. There is no prompt.
         * @param context to apply permissions to
         * @return whether permission already granted
         */
        fun hasStoragePermissions(context: Context?): Boolean {
            // Check if we have write permission
            return hasPermissions(context, *PERMISSIONS_STORAGE)
        }

        fun hasMicPermissions(context: Context?): Boolean {
            // Check if we have mic permission
            return hasPermissions(context, *PERMISSIONS_MIC)
        }

        // Utils

        /**
         * Shows permissions dialog<br></br>
         * NOTE: runs async
         */
        private fun requestPermissions(activity: Context?, permissions: Array<String>, requestId: Int) {
            if (!hasPermissions(activity, *permissions) && !Helpers.isGenymotion()) {
                if (activity is Activity) {
                    // We don't have permission so prompt the user
                    ActivityCompat.requestPermissions(
                        activity,
                        permissions,
                        requestId
                    )
                }
            }
        }

        /**
         * Only check. There is no prompt.
         * @param context to apply permissions to
         * @return whether permission already granted
         */
        private fun hasPermissions(context: Context?, vararg permissions: String): Boolean {
            if (context == null) {
                return false
            }

            for (permission in permissions) {
                val result = ActivityCompat.checkSelfPermission(context, permission)
                if (result != PackageManager.PERMISSION_GRANTED) {
                    return false
                }
            }

            return true
        }
    }
}
