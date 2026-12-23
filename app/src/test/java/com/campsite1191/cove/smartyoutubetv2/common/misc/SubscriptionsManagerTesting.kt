package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.di.SubscriptionsEntryPoint

/**
 * For the tests of other packages: the subscribed channels known, as if read (see SubscriptionsManager)
 */
object SubscriptionsManagerTesting {
    private const val ACCOUNT = "one@example.com"

    /**
     * @param channels the name of each subscribed channel by its id
     */
    fun setChannels(context: Context, channels: Map<String, String>) {
        val manager = SubscriptionsEntryPoint.from(context)
        manager.resetForTesting({ TestFlows.just(channels) }, { ACCOUNT })
        TestFlows.subscribe(manager.resolve())
    }

    /**
     * Nothing is known, and nothing can be read
     */
    fun reset(context: Context) {
        SubscriptionsEntryPoint.from(context).resetForTesting(
            { TestFlows.error<Map<String, String>>(IllegalStateException("No network")) },
            { ACCOUNT }
        )
    }
}
