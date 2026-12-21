package com.campsite1191.cove.manager;

import android.content.Context;

import java.util.Map;

import com.campsite1191.cove.di.SubscriptionsEntryPoint;
import com.campsite1191.cove.coroutines.TestFlows;

/**
 * For the tests of other packages: the subscribed channels known, as if read (see SubscriptionsManager)
 */
public final class SubscriptionsManagerTesting {
    private static final String ACCOUNT = "one@example.com";

    private SubscriptionsManagerTesting() {
    }

    /**
     * @param channels the name of each subscribed channel by its id
     */
    public static void setChannels(Context context, Map<String, String> channels) {
        SubscriptionsManager manager = SubscriptionsEntryPoint.from(context);
        manager.resetForTesting(() -> TestFlows.just(channels), () -> ACCOUNT);
        TestFlows.subscribe(manager.resolve());
    }

    /**
     * Nothing is known, and nothing can be read
     */
    public static void reset(Context context) {
        SubscriptionsEntryPoint.from(context).resetForTesting(() -> TestFlows.error(new IllegalStateException("No network")), () -> ACCOUNT);
    }
}
