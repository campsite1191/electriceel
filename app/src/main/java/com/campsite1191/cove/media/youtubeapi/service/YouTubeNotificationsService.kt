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
    override val notificationItems: MediaGroup? get() {
        checkSigned()

        return notificationServiceInt.items
    }

    override fun hideNotification(item: MediaItem?) {
        checkSigned()

        notificationServiceInt.hideNotification(item)
    }

    override fun updateNotificationState(state: NotificationState?) {
        checkSigned()

        notificationServiceInt.modifyNotification(state)
    }

    override val notificationItemsObserve: Flow<MediaGroup> get() = Coroutines.fromCallable { notificationItems }

    override fun hideNotificationObserve(item: MediaItem?): Flow<Unit> = Coroutines.fromRunnable { hideNotification(item) }

    override fun updateNotificationStateObserve(state: NotificationState?): Flow<Unit> = Coroutines.fromRunnable { updateNotificationState(state) }

    private fun checkSigned() {
        youTubeSignInService.checkAuth()
    }

    private val youTubeSignInService: YouTubeSignInService get() = YouTubeSignInService.instance
    private val notificationServiceInt: NotificationsServiceInt get() = NotificationsServiceIntWrapper
}
