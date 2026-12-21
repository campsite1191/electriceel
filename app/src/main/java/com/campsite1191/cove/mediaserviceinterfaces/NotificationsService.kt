package com.campsite1191.cove.mediaserviceinterfaces

import com.campsite1191.cove.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.mediaserviceinterfaces.data.NotificationState
import io.reactivex.Observable

interface NotificationsService {
    fun getNotificationItems(): MediaGroup?
    fun hideNotification(item: MediaItem?)
    fun setNotificationState(state: NotificationState?)

    fun getNotificationItemsObserve(): Observable<MediaGroup>
    fun hideNotificationObserve(item: MediaItem?): Observable<Void>
    fun setNotificationStateObserve(state: NotificationState?): Observable<Void>
}
