package com.liskovsoft.smartyoutubetv2.common.misc;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build.VERSION;
import android.os.Environment;
import android.provider.Settings;

/**
 * Android 11+'s "All files access" permission, for the file picker: Settings - Apps - Special app access
 */
public class AllFilesAccessHelper implements MotherActivity.OnResult {
    private static final int REQ_ALL_FILES_ACCESS = 1002;
    private final Context mContext;
    private Runnable mOnDone;

    public AllFilesAccessHelper(Context context) {
        mContext = context;
    }

    /**
     * Android 11+: Settings - Apps - Special app access - All files access
     */
    public boolean hasAllFilesAccess() {
        return VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager();
    }

    /**
     * Opens the "All files access" settings page of this app
     *
     * @return false if the page couldn't be shown (onDone won't be called)
     */
    public boolean requestAllFilesAccess(Runnable onDone) {
        if (VERSION.SDK_INT < 30 || !(mContext instanceof MotherActivity)) {
            return false;
        }

        Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", mContext.getPackageName(), null));

        if (intent.resolveActivity(mContext.getPackageManager()) == null) {
            return false;
        }

        mOnDone = onDone;
        ((MotherActivity) mContext).addOnResult(this);

        try {
            ((Activity) mContext).startActivityForResult(intent, REQ_ALL_FILES_ACCESS);
        } catch (ActivityNotFoundException e) {
            mOnDone = null;
            return false;
        }

        return true;
    }

    @Override
    public void onResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_ALL_FILES_ACCESS) {
            // The settings page always returns RESULT_CANCELED. Show what we have either way.
            Runnable onDone = mOnDone;
            mOnDone = null;
            if (onDone != null) {
                onDone.run();
            }
        }
    }
}
