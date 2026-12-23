package com.campsite1191.cove.media.youtubeapi.service

import com.campsite1191.cove.media.mediaserviceinterfaces.NotificationsService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.NotificationState
import com.campsite1191.cove.media.youtubeapi.notifications.NotificationsServiceInt
import com.campsite1191.cove.media.youtubeapi.notifications.NotificationsServiceIntWrapper
import com.campsite1191.cove.util.coroutines.Coroutines
import kotlinx.coroutines.flow.Flow

internal object YouTubeNotificationsService : NotificationsService {
    override fun getNotificationItems(): MediaGroup? {
        checkSigned()

        return getNotificationServiceInt().getItems()
    }

    override fun hideNotification(item: MediaItem?) {
        checkSigned()

        getNotificationServiceInt().hideNotification(item)
    }

    override fun setNotificationState(state: NotificationState?) {
        checkSigned()

        getNotificationServiceInt().modifyNotification(state)
    }

    override fun getNotificationItemsObserve(): Flow<MediaGroup> {
        return Coroutines.fromCallable { getNotificationItems() }
    }

    override fun hideNotificationObserve(item: MediaItem?): Flow<Unit> {
        return Coroutines.fromRunnable { hideNotification(item) }
    }

    override fun setNotificationStateObserve(state: NotificationState?): Flow<Unit> {
        return Coroutines.fromRunnable { setNotificationState(state) }
    }

    private fun checkSigned() {
        getYouTubeSignInService().checkAuth()
    }

    private fun getYouTubeSignInService(): YouTubeSignInService = YouTubeSignInService.instance()
    private fun getNotificationServiceInt(): NotificationsServiceInt = NotificationsServiceIntWrapper
}
