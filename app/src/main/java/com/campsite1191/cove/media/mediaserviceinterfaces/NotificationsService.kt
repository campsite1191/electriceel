package com.campsite1191.cove.media.mediaserviceinterfaces

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.NotificationState
import kotlinx.coroutines.flow.Flow

interface NotificationsService {
    val notificationItems: MediaGroup?
    fun hideNotification(item: MediaItem?)
    fun updateNotificationState(state: NotificationState?)

    val notificationItemsObserve: Flow<MediaGroup>
    fun hideNotificationObserve(item: MediaItem?): Flow<Unit>
    fun updateNotificationStateObserve(state: NotificationState?): Flow<Unit>
}
