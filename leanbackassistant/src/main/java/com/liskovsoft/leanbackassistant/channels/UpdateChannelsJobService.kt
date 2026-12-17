package com.liskovsoft.leanbackassistant.channels

import android.annotation.SuppressLint
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.AsyncTask
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import com.liskovsoft.sharedutils.prefs.GlobalPreferences

/**
 * JobScheduler task to synchronize the TV provider database with the desired list of channels and
 * programs.
 */
@SuppressLint("SpecifyJobSchedulerIdRange")
@RequiresApi(21)
class UpdateChannelsJobService : JobService() {
    private var mSynchronizeDatabaseTask: SynchronizeDatabaseTask? = null

    override fun onStartJob(jobParameters: JobParameters): Boolean {
        if (sInProgress) {
            Log.d(TAG, "Channels update job already in progress. Exiting...")
            return true
        }

        Log.d(TAG, "Starting Channels update job...")

        sInProgress = true

        val task = SynchronizeDatabaseTask(this, jobParameters)
        mSynchronizeDatabaseTask = task
        // NOTE: fetching channels in background
        task.execute()

        return true
    }

    override fun onStopJob(jobParameters: JobParameters): Boolean {
        mSynchronizeDatabaseTask?.cancel(true)
        mSynchronizeDatabaseTask = null

        sInProgress = false

        return true
    }

    /**
     * Publish any default channels not already published.
     */
    private inner class SynchronizeDatabaseTask(
        context: Context,
        private val mJobParameters: JobParameters
    ) : AsyncTask<Void, Void, Exception?>() {
        private val mTask = UpdateChannelsTask(context)

        override fun doInBackground(vararg params: Void?): Exception? {
            mTask.run()

            return null
        }

        override fun onPostExecute(e: Exception?) {
            if (e != null) {
                Log.e(TAG, "Oops. Exception while syncing: ${e.message}")
            } else {
                Log.d(TAG, "Channels synced successfully.")
            }

            sInProgress = false
            mSynchronizeDatabaseTask = null
            jobFinished(mJobParameters, false)
        }
    }

    companion object {
        private const val TAG = "UpdateChannelsJobService"
        private const val SYNC_JOB_ID = 1
        private var sInProgress = false

        @JvmStatic
        fun schedule(context: Context) {
            if (Build.VERSION.SDK_INT >= 23 && GlobalPreferences.instance(context).isChannelsServiceEnabled()) {
                Log.d(TAG, "Registering Channels update job...")
                val scheduler = context.getSystemService(JobScheduler::class.java) ?: return

                scheduler.schedule(
                    JobInfo.Builder(SYNC_JOB_ID, ComponentName(context, UpdateChannelsJobService::class.java))
                        .setPeriodic(20 * 60 * 1_000L)
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_NONE)
                        .setRequiresDeviceIdle(false)
                        .setRequiresCharging(false)
                        .build()
                )
            }
        }

        @JvmStatic
        fun cancel(context: Context) {
            if (Build.VERSION.SDK_INT >= 23 && GlobalPreferences.instance(context).isChannelsServiceEnabled()) {
                Log.d(TAG, "Registering Channels update job...")
                val scheduler = context.getSystemService(JobScheduler::class.java) ?: return

                scheduler.cancel(SYNC_JOB_ID)
            }
        }
    }
}
