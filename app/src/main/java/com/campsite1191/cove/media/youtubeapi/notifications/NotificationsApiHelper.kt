package com.campsite1191.cove.media.youtubeapi.notifications

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest
import com.campsite1191.cove.media.youtubeapi.common.helpers.innertubeRequest

internal object NotificationsApiHelper {
    val notificationsQuery: InnertubeRequest get() = innertubeRequest(AppClient.TV) {
        notificationsMenuRequestType = "NOTIFICATIONS_MENU_REQUEST_TYPE_INBOX"
    }

    fun getHideNotificationQuery(hideNotificationToken: String): InnertubeRequest = innertubeRequest(AppClient.TV) {
        serializedRecordNotificationInteractionsRequest = hideNotificationToken
    }

    fun getModifyNotificationQuery(modifyNotificationParams: String): InnertubeRequest = innertubeRequest(AppClient.TV) {
        params = modifyNotificationParams
    }
}
