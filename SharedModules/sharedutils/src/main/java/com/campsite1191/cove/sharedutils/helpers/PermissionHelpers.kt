package com.campsite1191.cove.sharedutils.helpers

import android.Manifest
import android.annotation.TargetApi
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Build.VERSION
import android.provider.Settings

import androidx.annotation.Nullable
import androidx.core.app.ActivityCompat

@TargetApi(16)
open class PermissionHelpers {
    companion object {
        // Storage Permissions
        const val REQUEST_EXTERNAL_STORAGE = 112
        private val PERMISSIONS_STORAGE = arrayOf(
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
            Manifest.permission.READ_EXTERNAL_STORAGE
        )

        // Mic Permissions
        const val REQUEST_MIC = 113
        private val PERMISSIONS_MIC = arrayOf(
            Manifest.permission.RECORD_AUDIO
        )

        // Overlay Permissions
        const val REQUEST_OVERLAY = 114
        private val PERMISSIONS_OVERLAY = arrayOf(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION
        )

        /**
         * Checks if the app has permission to access device storage<br></br>
         * If the app does not has permission then the user will be prompted to grant permissions<br></br>
         * Required for the {@link Context#getExternalCacheDir()}<br></br>
         * NOTE: runs async<br></br>
         *
         * @param context to apply permissions to
         */
        @JvmStatic
        fun verifyStoragePermissions(context: Context?) {
            requestPermissions(context, PERMISSIONS_STORAGE, REQUEST_EXTERNAL_STORAGE)
        }

        @JvmStatic
        fun verifyMicPermissions(context: Context?) {
            requestPermissions(context, PERMISSIONS_MIC, REQUEST_MIC)
        }

        @JvmStatic
        fun verifyOverlayPermissions(context: Context?) {
            if (Build.VERSION.SDK_INT >= 29 && !Settings.canDrawOverlays(context) && context is Activity) {
                //requestPermissions(context, PERMISSIONS_OVERLAY, REQUEST_OVERLAY);
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + context.applicationContext.packageName)
                )
                context.startActivityForResult(intent, REQUEST_OVERLAY)
            }
        }

        /**
         * Only check. There is no prompt.
         * @param context to apply permissions to
         * @return whether permission already granted
         */
        @JvmStatic
        fun hasStoragePermissions(context: Context?): Boolean {
            // Check if we have write permission
            return hasPermissions(context, *PERMISSIONS_STORAGE)
        }

        @JvmStatic
        fun hasMicPermissions(context: Context?): Boolean {
            // Check if we have mic permission
            return hasPermissions(context, *PERMISSIONS_MIC)
        }

        @JvmStatic
        fun hasOverlayPermissions(context: Context?): Boolean {
            return Build.VERSION.SDK_INT < 29 || Settings.canDrawOverlays(context) || !hasOverlayActivity(context)
        }

        @JvmStatic
        private fun hasOverlayActivity(context: Context?): Boolean {
            if (Build.VERSION.SDK_INT >= 29) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + context!!.applicationContext.packageName)
                )

                val packageManager = context.packageManager

                return intent.resolveActivity(packageManager) != null
            }

            return false
        }

        // Utils

        /**
         * Shows permissions dialog<br></br>
         * NOTE: runs async
         */
        @JvmStatic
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
        @JvmStatic
        private fun hasPermissions(@Nullable context: Context?, vararg permissions: String): Boolean {
            if (context == null) {
                return false
            }

            if (VERSION.SDK_INT >= 23) {
                for (permission in permissions) {
                    val result = ActivityCompat.checkSelfPermission(context, permission)
                    if (result != PackageManager.PERMISSION_GRANTED) {
                        return false
                    }
                }
            }

            return true
        }

        @JvmStatic
        fun hasPermission(@Nullable context: Context?, permission: String): Boolean {
            if (context == null) {
                return false
            }

            return PackageManager.PERMISSION_GRANTED == context.packageManager.checkPermission(
                permission, context.packageName
            )
        }
    }
}
