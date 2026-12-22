package com.campsite1191.cove.media.youtubeapi.notifications.gen

import kotlinx.serialization.Serializable

@Serializable
internal data class NotificationsResult(
    val actions: List<NotificationAction?>? = null
)
