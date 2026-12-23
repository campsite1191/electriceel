package com.campsite1191.cove.media.youtubeapi.notifications

import com.campsite1191.cove.media.youtubeapi.common.helpers.InnertubeRequest

import com.campsite1191.cove.media.googlecommon.common.converters.json.WithJson
import com.campsite1191.cove.media.youtubeapi.notifications.gen.NotificationsResult
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

@WithJson
internal interface NotificationsApi {
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/notification/get_notification_menu")
    fun getNotifications(@Body notificationsQuery: InnertubeRequest): Call<NotificationsResult?>?

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/notification/record_interactions")
    fun getHideNotification(@Body hideNotificationQuery: InnertubeRequest): Call<Void>

    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/notification/modify_channel_preference")
    fun getModifyNotification(@Body modifyNotificationQuery: InnertubeRequest): Call<Void>
}
