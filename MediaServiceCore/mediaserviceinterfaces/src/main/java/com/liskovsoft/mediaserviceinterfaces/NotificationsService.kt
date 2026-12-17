package com.liskovsoft.mediaserviceinterfaces

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.NotificationState
import io.reactivex.Observable

@JvmSuppressWildcards
interface NotificationsService {
    fun getNotificationItems(): MediaGroup?
    fun hideNotification(item: MediaItem?)
    fun setNotificationState(state: NotificationState?)

    fun getNotificationItemsObserve(): Observable<MediaGroup>
    fun hideNotificationObserve(item: MediaItem?): Observable<Void>
    fun setNotificationStateObserve(state: NotificationState?): Observable<Void>
}
