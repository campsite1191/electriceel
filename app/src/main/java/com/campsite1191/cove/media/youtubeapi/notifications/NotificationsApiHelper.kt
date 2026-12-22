package com.campsite1191.cove.media.youtubeapi.notifications

import com.campsite1191.cove.media.youtubeapi.common.helpers.PostDataHelper
import okhttp3.RequestBody

internal object NotificationsApiHelper {
    fun getNotificationsQuery(): RequestBody {
        return PostDataHelper.createQueryTV("\"notificationsMenuRequestType\":\"NOTIFICATIONS_MENU_REQUEST_TYPE_INBOX\"")
    }

    fun getHideNotificationQuery(hideNotificationToken: String): RequestBody {
        return PostDataHelper.createQueryTV("\"serializedRecordNotificationInteractionsRequest\":\"$hideNotificationToken\"")
    }

    fun getModifyNotificationQuery(modifyNotificationParams: String): RequestBody {
        return PostDataHelper.createQueryTV("\"params\":\"$modifyNotificationParams\"")
    }
}
