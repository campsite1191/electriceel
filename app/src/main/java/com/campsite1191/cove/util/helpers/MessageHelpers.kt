package com.campsite1191.cove.util.helpers

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import com.campsite1191.cove.R

open class MessageHelpers {
    companion object {
        private const val MAX_LEN = 300
        private const val CLEANUP_TIMEOUT_MS = 5_000
        private var lastToast: Toast? = null
        private val cleanupAction = Runnable(::cancelToasts)
        private val mainHandler = Handler.createAsync(Looper.getMainLooper())
        private var textSize = 0f

        fun showMessage(ctx: Context?, TAG: String?, ex: Throwable?) {
            showMessage(ctx, "$TAG: %s", Helpers.toString(ex))
        }

        fun showMessage(ctx: Context?, template: String?, vararg params: Any?) {
            showMessage(ctx, java.lang.String.format(template, *params))
        }

        fun showMessage(ctx: Context?, msg: String?) {
            showMessage(ctx, msg, false)
        }

        fun showMessage(ctx: Context?, msg: String?, isLong: Boolean) {
            if (ctx == null || msg == null || msg.isEmpty()) {
                return
            }

            val context = ctx.applicationContext // memory leak fix

            val toast = {
                try {
                    val finalMsg = Helpers.ellipsize(msg, MAX_LEN)
                    val currentToast = Toast.makeText(context, finalMsg, if (isLong) Toast.LENGTH_LONG else Toast.LENGTH_SHORT)
                    fixTextSize(currentToast, context)
                    addAndCancelPrev(currentToast)
                    currentToast.show()

                    setupCleanup()
                } catch (ex: Exception) { // NPE fix
                    ex.printStackTrace()
                }
            }

            if (Looper.myLooper() == Looper.getMainLooper()) {
                toast()
            } else {
                Handler.createAsync(Looper.getMainLooper()).post { toast() }
            }
        }

        /**
         * Shows toast message.<br></br>
         * Uses resource id as message.
         * @param ctx context
         * @param resId resource id
         */
        fun showMessage(ctx: Context?, resId: Int) {
            if (ctx != null) {
                showMessage(ctx, ctx.resources.getString(resId))
            }
        }

        /**
         * Shows formatted toast message.<br></br>
         * Uses resource id as message.
         * @param ctx context
         * @param resId resource id
         * @param formatArgs format arguments
         */
        fun showMessage(ctx: Context?, resId: Int, vararg formatArgs: Any?) {
            if (ctx != null) {
                showMessage(ctx, ctx.resources.getString(resId, *formatArgs))
            }
        }

        /**
         * Shows long toast message.<br></br>
         * Uses resource id as message.
         * @param ctx context
         * @param resId resource id
         */
        fun showLongMessage(ctx: Context?, resId: Int) {
            if (ctx != null) {
                showLongMessage(ctx, ctx.resources.getString(resId))
            }
        }

        fun showLongMessage(ctx: Context?, msg: String?) {
            if (ctx != null) {
                showMessage(ctx, msg, true)
            }
        }

        fun showLongMessage(ctx: Context?, template: String?, vararg params: Any?) {
            if (ctx != null) {
                showMessage(ctx, java.lang.String.format(template, *params), true)
            }
        }

        fun showLongMessageEndPause(context: Context?, resId: Int) {
            showLongMessage(context, resId)

            try {
                Thread.sleep(5_000)
            } catch (e: InterruptedException) {
                e.printStackTrace()
            }
        }

        fun cancelToasts() {
            if (lastToast != null) {
                lastToast?.cancel()
                lastToast = null
            }
        }

        private fun fixTextSize(toast: Toast, context: Context) {
            if (textSize == 0f) {
                // Maintain text size between app rebooting
                textSize = context.resources.getDimension(R.dimen.dialog_text_size)
            }

            val messageTextView = extractMessageView(toast)

            if (messageTextView != null) {
                messageTextView.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize)
            }
        }

        private fun addAndCancelPrev(newToast: Toast) {
            cancelToasts()

            lastToast = newToast
        }

        @Suppress("DEPRECATION")
        private fun extractMessageView(toast: Toast): TextView? {
            val group = toast.view as ViewGroup?

            if (group == null) {
                return null
            }

            return group.getChildAt(0) as TextView?
        }

        private fun setupCleanup() {
            mainHandler.removeCallbacks(cleanupAction)
            mainHandler.postDelayed(cleanupAction, CLEANUP_TIMEOUT_MS.toLong())
        }
    }
}
