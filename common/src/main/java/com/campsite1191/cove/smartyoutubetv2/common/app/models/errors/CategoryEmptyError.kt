package com.campsite1191.cove.smartyoutubetv2.common.app.models.errors

import android.content.Context
import androidx.annotation.Nullable
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.YTSignInPresenter
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.sharedutils.helpers.Helpers

class CategoryEmptyError(private val mContext: Context, @Nullable private val mError: Throwable?) : ErrorFragmentData {
    val error: Throwable?
        get() = mError

    override fun onAction() {
        YTSignInPresenter.instance(mContext).start()
    }

    override val message: String
        get() {
            var result = mContext.getString(R.string.msg_cant_load_content)

            // Its request failed: why, and the server's host, e.g. "HTTP 429 (www.youtube.com)" (see ErrorMessages#describe), after the
            // first line ("Can't load content. refused (www.youtube.com)"). A line of its own cut the last of what to check (the classic
            // skin shows 7 lines under the image, see ErrorDialogFragment) and moved the centered image up.
            if (ErrorMessages.isNullResult(mError)) {
                if (ErrorMessages.isEmptyResult(mError)) {
                    return result
                }

                val reason = ErrorMessages.describe(mError)
                val firstLineEnd = result.indexOf('\n')

                return if (firstLineEnd >= 0) result.substring(0, firstLineEnd) + " " + reason + result.substring(firstLineEnd)
                       else result + " " + reason
            }

            if (mError != null) {
                val className = mError.javaClass.simpleName
                // Why and from which host first: the stack trace named a host only when a message had its URL
                result = String.format("%s\n%s: %s", ErrorMessages.describe(mError), className, Utils.getStackTraceAsString(mError))
                //result = mError.getMessage();
            }
            return result
        }

    override val actionText: String?
        get() = if (mError != null && Helpers.startsWith(mError.message, "AuthError")) mContext.getString(R.string.action_signin) else null
}
