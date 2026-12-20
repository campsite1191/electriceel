package com.campsite1191.cove.smartyoutubetv2.common.utils

import android.content.Context

/**
 * The password prompts of the app: typed on the keyboard.
 */
class PasswordDialog private constructor() {
    companion object {
        /**
         * Asks for the password
         *
         * @param stored what was saved, null when there's nothing to check against (a new password)
         */
        @JvmStatic
        fun showCheck(context: Context, title: String, stored: String?, onChange: SimpleEditDialog.OnChange, onDismiss: Runnable?) {
            SimpleEditDialog.showPassword(context, title, null, onChange, onDismiss)
        }

        @JvmStatic
        fun showCheck(context: Context, title: String, stored: String?, onChange: SimpleEditDialog.OnChange) {
            showCheck(context, title, stored, onChange, null)
        }

        /**
         * Asks for the new password
         */
        @JvmStatic
        fun showNew(context: Context, title: String, onChange: SimpleEditDialog.OnChange) {
            SimpleEditDialog.showPassword(context, title, null, onChange)
        }
    }
}
