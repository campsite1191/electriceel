package com.campsite1191.cove.smartyoutubetv2.common.utils;

import android.content.Context;

/**
 * The password prompts of the app: typed on the keyboard.
 */
public class PasswordDialog {
    private PasswordDialog() {
    }

    /**
     * Asks for the password
     *
     * @param stored what was saved, null when there's nothing to check against (a new password)
     */
    public static void showCheck(Context context, String title, String stored, SimpleEditDialog.OnChange onChange, Runnable onDismiss) {
        SimpleEditDialog.showPassword(context, title, null, onChange, onDismiss);
    }

    public static void showCheck(Context context, String title, String stored, SimpleEditDialog.OnChange onChange) {
        showCheck(context, title, stored, onChange, null);
    }

    /**
     * Asks for the new password
     */
    public static void showNew(Context context, String title, SimpleEditDialog.OnChange onChange) {
        SimpleEditDialog.showPassword(context, title, null, onChange);
    }
}
