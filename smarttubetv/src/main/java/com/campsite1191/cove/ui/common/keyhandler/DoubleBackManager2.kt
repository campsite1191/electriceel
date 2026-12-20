package com.campsite1191.cove.ui.common.keyhandler

import android.content.Context
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers

class DoubleBackManager2(private val context: Context) {
    private var repeatCount = 0
    private var msgShownTimeMs = 0L

    fun enableDoubleBackExit(onDoubleBack: Runnable) {
        // Reset if the user didn't do second press within interval
        if (System.currentTimeMillis() - msgShownTimeMs > 5_000) {
            resetBackPressed()
        }

        repeatCount++

        // same event fires multiple times
        val isDoubleBackPressed = repeatCount >= DEFAULT_REPEAT_COUNT

        showMsg()

        if (isDoubleBackPressed) {
            onDoubleBack.run()
        }
    }

    private fun showMsg() {
        if (repeatCount == DEFAULT_REPEAT_COUNT - 1) {
            MessageHelpers.showMessage(context, com.campsite1191.cove.smartyoutubetv2.common.R.string.msg_press_again_to_exit)
            msgShownTimeMs = System.currentTimeMillis()
        }
    }

    private fun resetBackPressed() {
        repeatCount = 0
    }

    private companion object {
        private const val DEFAULT_REPEAT_COUNT = 2
    }
}
