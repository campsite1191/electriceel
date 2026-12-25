package com.campsite1191.cove.media.youtubeapi.notifications.gen

import com.campsite1191.cove.media.youtubeapi.common.models.gen.notificationToken
import com.campsite1191.cove.media.youtubeapi.common.models.gen.textValue

internal val NotificationsResult.items: List<NotificationItem?>? get() = 
    actions?.firstOrNull()?.openPopupAction?.popup?.multiPageMenuRenderer?.sections?.firstOrNull()?.multiPageMenuNotificationSectionRenderer?.items

internal val NotificationItem.videoIdProp get() = notificationRenderer?.navigationEndpoint?.watchEndpoint?.videoId
internal val NotificationItem.thumbnailsProp get() = notificationRenderer?.videoThumbnail
internal val NotificationItem.messageProp get() = notificationRenderer?.shortMessage?.textValue
internal val NotificationItem.publishedTime get() = notificationRenderer?.sentTimeText?.textValue
internal val NotificationItem.notificationToken get() = notificationRenderer?.contextualMenu?.notificationToken
internal val NotificationItem.titleProp get() = messageProp?.split(":", limit = 2)?.getOrNull(1)?.trim() ?: messageProp
internal val NotificationItem.userName get() = messageProp?.split(":", limit = 2)?.getOrNull(0)
