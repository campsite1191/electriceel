package com.campsite1191.cove.media.mediaserviceinterfaces

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.NotificationState
import kotlinx.coroutines.flow.Flow

interface NotificationsService {
    fun getNotificationItems(): MediaGroup?
    fun hideNotification(item: MediaItem?)
    fun setNotificationState(state: NotificationState?)

    fun getNotificationItemsObserve(): Flow<MediaGroup>
    fun hideNotificationObserve(item: MediaItem?): Flow<Unit>
    fun setNotificationStateObserve(state: NotificationState?): Flow<Unit>
}
