package com.campsite1191.cove.manager

import android.content.Context

import com.campsite1191.cove.di.SubscriptionsEntryPoint
import com.campsite1191.cove.presenter.dialogs.menu.providers.channelgroup.ChannelGroupServiceWrapper
import com.campsite1191.cove.config.prefs.ChannelGroupFilterData

/**
 * Hides the videos of the channels in any subscription group from the areas picked (see ChannelGroupFilterData), and the videos of
 * every subscribed channel from the areas picked for them (see SubscriptionsManager).<br></br>
 * A channel is known by its id, or by its name when the card has none (most TV cards): the name it had when it was added to the group,
 * or the one it has now among the subscriptions.
 * A collaboration ("X and Y") by the name of each of its channels too, unless it's known to be one channel (see CollaborationManager).
 */
class ChannelGroupFilter private constructor() {
    private fun interface Channels {
        /**
         * By the id when there's one, otherwise by the name
         */
        fun contains(channelId: String?, name: String?): Boolean
    }

    companion object {
        /**
         * A channel of a subscription group, in the areas picked for them
         *
         * @param area a section id or ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW
         */
        @JvmStatic
        fun isHidden(context: Context, area: Int, channelId: String?, author: String?): Boolean {
            if (!ChannelGroupFilterData.instance(context).isHidden(area)) {
                return false
            }

            val channelGroupService = ChannelGroupServiceWrapper.instance(context)!!
            val subscriptionsManager = SubscriptionsEntryPoint.from(context)

            return isChannelOf(context, Channels { id, name -> channelGroupService.containsChannel(id, name, subscriptionsManager) }, channelId, author)
        }

        /**
         * A subscribed channel, in the areas picked for every subscribed channel
         *
         * @param area a section id (see ChannelGroupFilterData.isSupportedSubscribedArea)
         */
        @JvmStatic
        fun isSubscribedHidden(context: Context, area: Int, channelId: String?, author: String?): Boolean {
            if (!ChannelGroupFilterData.instance(context).isSubscribedHidden(area)) {
                return false
            }

            val subscriptionsManager = SubscriptionsEntryPoint.from(context)

            return isChannelOf(context, Channels { id, name -> subscriptionsManager.contains(id, name) }, channelId, author)
        }

        private fun isChannelOf(context: Context, channels: Channels, channelId: String?, author: String?): Boolean {
            if (channels.contains(channelId, author)) {
                return true
            }

            if (!CollaborationManager.isCandidate(author) || CollaborationManager.instance(context).getCachedResult(author) == false) {
                return false
            }

            for (name in CollaborationManager.getChannelNames(author)) {
                if (channels.contains(null, name)) {
                    return true
                }
            }

            return false
        }
    }
}
