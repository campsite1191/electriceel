package com.campsite1191.cove.media.youtubeapi.notifications

import androidx.core.view.isNotEmpty
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.NotificationState
import com.campsite1191.cove.media.youtubeapi.common.models.impl.NotificationStateImpl

internal object NotificationsServiceIntWrapper : NotificationsServiceInt() {
    override fun getItems(): MediaGroup? = try {
        super.getItems()
    } catch (e: IllegalStateException) {
        // The inbox doesn't take the TV sign-in: the videos of the channels with the bell on All among the Subscriptions instead.
        // Not their RSS feeds, which fail most of the time.
        NotificationStorage.syncWithAccount()
        NotificationStorage.getChannels()?.takeIf { it.isNotEmpty() }?.let { NotificationFeed.getItems(it.toSet()) }
    }

    override fun modifyNotification(notificationState: NotificationState?) {
        if (notificationState is NotificationStateImpl) {
            if (notificationState.index == NotificationStorage.STATE_ALL) {
                NotificationStorage.addChannel(notificationState.channelId)
            } else {
                NotificationStorage.removeChannel(notificationState.channelId)
            }
        }

        try {
            super.modifyNotification(notificationState)
        } catch (e: IllegalStateException) {
            // Notification cannot be modified
        }
    }
}
