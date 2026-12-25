package com.campsite1191.cove.media.youtubeapi.notifications

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.NotificationState
import com.campsite1191.cove.media.youtubeapi.actions.ActionsServiceWrapper
import com.campsite1191.cove.media.youtubeapi.channelgroups.ChannelGroupServiceImpl
import com.campsite1191.cove.media.youtubeapi.common.models.impl.NotificationStateImpl
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.NotificationsMediaGroup
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem.NotificationMediaItem

internal open class NotificationsServiceInt {
    private val service: NotificationsApi = RetrofitHelper.create(NotificationsApi::class.java)

    open val items: MediaGroup? get() {
        val result = service.getNotifications(NotificationsApiHelper.notificationsQuery)

        return RetrofitHelper.getWithErrors(result)?.let { NotificationsMediaGroup(it) }
    }

    open fun hideNotification(item: MediaItem?) {
        if (item is NotificationMediaItem) {
            hideNotification(item.hideNotificationToken)
        }
    }

    open fun modifyNotification(notificationState: NotificationState?) {
        if (notificationState is NotificationStateImpl) {
            notificationState.updateSelected()

            // if (!notificationState.isSubscribed) {
            //    ActionsService.instance().subscribe(notificationState.channelId, notificationState.params)
            // }

            // Fix bug when notification cannot be modified. Only a channel not subscribed now: the bell of a subscribed one is
            // changed as it is. Not the state of the video's info, as the channel can be unsubscribed since (see ActionsServiceWrapper).
            val channelId = notificationState.channelId
            if (channelId == null || !ChannelGroupServiceImpl.isSubscribed(channelId)) {
                ActionsServiceWrapper.instance.subscribe(channelId, notificationState.params)
            }

            modifyNotification(notificationState.stateParams)
        }
    }

    private fun hideNotification(hideNotificationToken: String?) {
        if (hideNotificationToken == null) {
            return
        }

        val result = service.getHideNotification(NotificationsApiHelper.getHideNotificationQuery(hideNotificationToken))

        RetrofitHelper.get(result)
    }

    private fun modifyNotification(modifyNotificationParams: String?) {
        if (modifyNotificationParams == null) {
            return
        }

        val result = service.getModifyNotification(NotificationsApiHelper.getModifyNotificationQuery(modifyNotificationParams))

        RetrofitHelper.getWithErrors(result)
    }
}
