package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import okhttp3.Call;
import okhttp3.Request;

/**
 * The player's OkHttp calls, each canceled with its load (see #install). A seek cancels the loads going on, but
 * OkHttp's socket read doesn't end on the loader thread's interrupt, as Cronet's wait does: a request the server held (a live
 * stream's next segment) kept the seek waiting until it was answered or timed out. On 2026-11-15, the first rewind at a live stream's
 * head played again 1.6-5 s after the key over OkHttp, the default engine on SHIELD, and 0.3-0.6 s over Cronet.<br/>
 * ExoPlayer 2's Loader told a canceled load's thread to a listener; Media3's Loader has no such hook, so a watcher polls the
 * load thread's interrupt flag instead (Media3's Loader interrupts that thread on cancel) and cancels the call then.
 */
public final class CancelableCalls implements Call.Factory {
    private static final long WATCH_MS = 10 * 60_000;
    /**
     * The newest call of each loader's thread, kept until the thread is gone
     */
    private static final Map<Thread, Call> sCalls = Collections.synchronizedMap(new WeakHashMap<>());
    private final Call.Factory mDelegate;

    public CancelableCalls(Call.Factory delegate) {
        mDelegate = delegate;
    }

    /**
     * Before any player's calls: the loads canceled from then on abort their call. Kept for the callers that install it: the
     * watcher above needs no installation, a call is watched from when it's made on a load's thread.
     */
    public static void install() {
        // Nothing to install: see the class javadoc
    }

    @NonNull
    @Override
    public Call newCall(@NonNull Request request) {
        Call call = mDelegate.newCall(request);

        // A load's: made on its loader's thread, or on one of its own for it (see HedgedDataSource, which tells it as the load's),
        // found by the loader's thread. Media3's loaders aren't told apart by CurrentLoad (see CurrentLoad), so theirs are found
        // by their thread's name ("ExoPlayer:Loader:...").
        // Not a prefetch's (see SabrLivePrefetcher), which no load waits for.
        Thread loadThread = CurrentLoad.getCurrentLoadThread();

        if (loadThread == null && Thread.currentThread().getName().startsWith("ExoPlayer:Loader:")) {
            loadThread = Thread.currentThread();
        }

        if (loadThread != null) {
            sCalls.put(loadThread, call);
            watch(loadThread, call);
        }

        return call;
    }

    /**
     * Cancels the call if its load's thread is interrupted (a canceled load, see the class javadoc), till another call takes
     * the thread's place or the wait runs out: a load's response may be read for a long while.
     */
    private static void watch(Thread loadThread, Call call) {
        Thread watcher = new Thread(() -> {
            long deadline = System.currentTimeMillis() + WATCH_MS;

            while (System.currentTimeMillis() < deadline) {
                if (sCalls.get(loadThread) != call || call.isCanceled()) {
                    return;
                }

                if (loadThread.isInterrupted()) {
                    call.cancel();
                    return;
                }

                try {
                    Thread.sleep(5);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }, "CancelableCallsWatch");

        watcher.setDaemon(true);
        watcher.start();
    }

    /**
     * The canceled load's call, if it made one: cancel() ends a read blocked on its socket at once. A call that's over already isn't
     * affected. One the load makes after the cancel isn't canceled: it runs its course, as every call did before.
     */
    @VisibleForTesting
    static void onLoadCanceled(Thread loadThread) {
        Call call = sCalls.remove(loadThread);

        if (call != null) {
            call.cancel();
        }
    }

    @Nullable
    @VisibleForTesting
    static Call getCall(Thread thread) {
        return sCalls.get(thread);
    }
}
