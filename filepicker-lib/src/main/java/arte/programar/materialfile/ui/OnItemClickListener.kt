package arte.programar.materialfile.ui

import android.os.SystemClock
import android.view.View

internal interface OnItemClickListener {
    fun onItemClick(view: View, position: Int)

    abstract class ThrottleClickListener : OnItemClickListener {

        private var lastClickTime: Long = 0

        abstract fun onItemClickThrottled(view: View, position: Int)

        override fun onItemClick(view: View, position: Int) {
            val currentClickTime = SystemClock.uptimeMillis()
            val elapsedTime = currentClickTime - lastClickTime

            lastClickTime = currentClickTime

            if (elapsedTime <= MIN_CLICK_INTERVAL) {
                return
            }

            onItemClickThrottled(view, position)
        }

        companion object {
            private const val MIN_CLICK_INTERVAL = 600L
        }
    }
}
