package com.campsite1191.cove.media.youtubeapi.notifications.gen

import kotlinx.serialization.Serializable

import com.campsite1191.cove.media.youtubeapi.common.models.gen.MenuWrapper
import com.campsite1191.cove.media.youtubeapi.common.models.gen.NavigationEndpointItem
import com.campsite1191.cove.media.youtubeapi.common.models.gen.TextItem
import com.campsite1191.cove.media.youtubeapi.common.models.gen.ThumbnailItem

@Serializable
internal data class NotificationAction(
    val openPopupAction: OpenPopupAction? = null
) {
    @Serializable
    data class OpenPopupAction(
        val popup: Popup? = null
    ) {
        @Serializable
        data class Popup(
            val multiPageMenuRenderer: MultiPageMenuRenderer? = null
        ) {
            @Serializable
            data class MultiPageMenuRenderer(
                val sections: List<MenuSection?>? = null
            ) {
                @Serializable
                data class MenuSection(
                    val multiPageMenuNotificationSectionRenderer: MultiPageMenuNotificationSectionRenderer? = null
                ) {
                    @Serializable
                    data class MultiPageMenuNotificationSectionRenderer(
                        val items: List<NotificationItem?>? = null
                    )
                }
            }
        }
    }
}

@Serializable
internal data class NotificationItem(
    val notificationRenderer: NotificationRenderer? = null
) {
    @Serializable
    data class NotificationRenderer(
        val thumbnail: ThumbnailItem? = null,
        val videoThumbnail: ThumbnailItem? = null,
        val shortMessage: TextItem? = null,
        val sentTimeText: TextItem? = null,
        val contextualMenu: MenuWrapper? = null,
        val navigationEndpoint: NavigationEndpointItem? = null
    )
}