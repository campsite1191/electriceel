package com.campsite1191.cove.smartyoutubetv2.common.prefs.common

import com.campsite1191.cove.sharedutils.prefs.SharedPreferencesBase
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils

/**
 * A save posted to the main thread that knows whether it's still waiting: flush saves now only what's waiting. Saving
 * unasked would write the values never saved (the defaults) too, and the storage sync would take them for changes made here
 * (see AppPrefs.persistPendingData).
 */
class PendingSave(private val save: Runnable) : Runnable {
    @Volatile
    private var isPending = false // set by a save posted from another thread too

    fun post() {
        isPending = true
        Utils.post(this)
    }

    fun postDelayed(delayMs: Long) {
        isPending = true
        Utils.postDelayed(this, delayMs)
    }

    /**
     * Dropped: the values are read again (another account, or the sync changed them)
     */
    fun cancel() {
        isPending = false
        Utils.removeCallbacks(this)
    }

    /**
     * Saves now, if a save is waiting
     */
    fun flush() {
        if (isPending) {
            cancel()
            save.run()
        }
    }

    /**
     * Its files written on another thread: a slow disk syncing one held the main thread, where this runs, till the app was called not
     * responding (see SharedPreferencesBase.writeInBackground). A flush writes them on the caller's thread.
     */
    override fun run() {
        isPending = false
        SharedPreferencesBase.writeInBackground(save)
    }
}
