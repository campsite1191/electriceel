package com.campsite1191.cove.model.errors

import android.content.Context
import androidx.annotation.Nullable
import com.campsite1191.cove.R
import com.campsite1191.cove.di.YTSignInEntryPoint
import com.campsite1191.cove.util.ErrorMessages
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers

class CategoryEmptyError(private val context: Context, val error: Throwable?) : ErrorFragmentData {
    override fun onAction() {
        YTSignInEntryPoint.from(context).start()
    }

    override val message: String
        get() {
            var result = context.getString(R.string.msg_cant_load_content)

            // Its request failed: why, and the server's host, e.g. "HTTP 429 (www.youtube.com)" (see ErrorMessages#describe), after the
            // first line ("Can't load content. refused (www.youtube.com)"). A line of its own cut the last of what to check (the classic
            // skin shows 7 lines under the image, see ErrorDialogFragment) and moved the centered image up.
            if (ErrorMessages.isNullResult(error)) {
                if (ErrorMessages.isEmptyResult(error)) {
                    return result
                }

                val reason = ErrorMessages.describe(error)
                val firstLineEnd = result.indexOf('\n')

                return if (firstLineEnd >= 0) {
                    result.substring(0, firstLineEnd) + " " + reason + result.substring(firstLineEnd)
                } else {
                    result + " " + reason
                }
            }

            if (error != null) {
                val className = error.javaClass.simpleName
                // Why and from which host first: the stack trace named a host only when a message had its URL
                result = String.format("%s\n%s: %s", ErrorMessages.describe(error), className, Utils.getStackTraceAsString(error))
                // result = error.getMessage();
            }
            return result
        }

    override val actionText: String?
        get() = if (error != null && Helpers.startsWith(error.message, "AuthError")) context.getString(R.string.action_signin) else null
}
