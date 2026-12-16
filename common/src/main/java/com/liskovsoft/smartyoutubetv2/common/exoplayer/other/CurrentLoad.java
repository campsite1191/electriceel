package com.liskovsoft.smartyoutubetv2.common.exoplayer.other;

import androidx.annotation.Nullable;
import androidx.media3.exoplayer.upstream.Loader;

/**
 * The load a request is of, as ExoPlayer 2's Loader told it on the loader's thread.
 * Media3's Loader keeps no such thread-local and no hook to set one: in production this is
 * mostly unset (the diagnostics that name a load by it degrade to unnamed), but the app's own
 * hedged threads still propagate what was captured, and tests set it explicitly.
 */
public final class CurrentLoad {
    private static final ThreadLocal<Loader.Loadable> sLoadable = new ThreadLocal<>();
    private static final ThreadLocal<Thread> sThread = new ThreadLocal<>();

    private CurrentLoad() {
    }

    @Nullable
    public static Loader.Loadable getCurrentLoadable() {
        return sLoadable.get();
    }

    @Nullable
    public static Thread getCurrentLoadThread() {
        return sThread.get();
    }

    public static void setCurrentLoad(@Nullable Loader.Loadable loadable, @Nullable Thread thread) {
        if (loadable == null && thread == null) {
            sLoadable.remove();
            sThread.remove();
        } else {
            sLoadable.set(loadable);
            sThread.set(thread);
        }
    }
}
