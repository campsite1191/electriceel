package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

import androidx.media3.exoplayer.upstream.Loader

/**
 * The load a request is of, as ExoPlayer 2's Loader told it on the loader's thread.
 * Media3's Loader keeps no such thread-local and no hook to set one: in production this is
 * mostly unset (the diagnostics that name a load by it degrade to unnamed), but the app's own
 * hedged threads still propagate what was captured, and tests set it explicitly.
 */
object CurrentLoad {

    private val loadable = ThreadLocal<Loader.Loadable>()
    private val thread = ThreadLocal<Thread>()

    @JvmStatic
    fun getCurrentLoadable(): Loader.Loadable? = loadable.get()

    @JvmStatic
    fun getCurrentLoadThread(): Thread? = thread.get()

    @JvmStatic
    fun setCurrentLoad(loadable: Loader.Loadable?, thread: Thread?) {
        if (loadable == null && thread == null) {
            this.loadable.remove()
            this.thread.remove()
        } else {
            this.loadable.set(loadable)
            this.thread.set(thread)
        }
    }
}
