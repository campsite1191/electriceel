package com.liskovsoft.leanbackassistant.channels

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker.Result
import androidx.work.PeriodicWorkRequest
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.liskovsoft.leanbackassistant.utils.SafeWorkManager
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import java.util.concurrent.TimeUnit

/**
 * Work to synchronize the TV provider database with the desired list of channels and programs.
 */
@RequiresApi(21)
class UpdateChannelsWorker(context: Context, workerParams: WorkerParameters) :
    Worker(context, workerParams) {
    private val mTask = UpdateChannelsTask(context)

    /**
     * Enqueues the work, or cancels it when the channels service is disabled: the work enqueued before would keep running
     */
    override fun doWork(): Result {
        Log.d(TAG, "Starting worker $this...")

        // Enqueued before the channels service was disabled: removes itself, even when the app isn't started again
        if (!GlobalPreferences.instance(applicationContext).isChannelsServiceEnabled()) {
            cancel(applicationContext)
            return Result.success()
        }

        // Foreground ⇒ possible playback; skip sync to avoid CPU contention during video decode (#6234)
        if (!Helpers.isAppInForeground() || sIsWorkScheduled) {
            sIsWorkScheduled = false
            mTask.run()
        }

        return Result.success()
    }

    companion object {
        private const val TAG = "UpdateChannelsWorker"
        private const val WORK_NAME = "Update channels"
        private const val REPEAT_INTERVAL_MINUTES = 15L
        @Volatile
        private var sIsWorkScheduled = false

        /**
         * Enqueues the work, or cancels it when the channels service is disabled: the work enqueued before would keep running
         */
        @JvmStatic
        fun schedule(context: Context) {
            if (Build.VERSION.SDK_INT >= 23 && GlobalPreferences.instance(context).isChannelsServiceEnabled()) {
                sIsWorkScheduled = true

                val workManager = SafeWorkManager.getInstance(context)

                workManager.enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
                    PeriodicWorkRequest.Builder(
                        UpdateChannelsWorker::class.java,
                        REPEAT_INTERVAL_MINUTES,
                        TimeUnit.MINUTES
                    ).addTag(WORK_NAME).build()
                )
            } else {
                cancel(context)
            }
        }

        @JvmStatic
        fun cancel(context: Context) {
            if (Build.VERSION.SDK_INT >= 23) {
                Log.d(TAG, "Unregistering Channels update job...")

                val workManager = SafeWorkManager.getInstance(context)
                workManager.cancelUniqueWork(WORK_NAME)
            }
        }
    }
}
