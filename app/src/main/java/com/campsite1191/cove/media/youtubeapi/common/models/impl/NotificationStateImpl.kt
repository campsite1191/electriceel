package com.campsite1191.cove.media.youtubeapi.common.models.impl

import com.campsite1191.cove.media.mediaserviceinterfaces.data.NotificationState
import com.campsite1191.cove.media.youtubeapi.common.models.gen.NotificationStateItem
import com.campsite1191.cove.media.youtubeapi.common.models.gen.stateId
import com.campsite1191.cove.media.youtubeapi.common.models.gen.stateParams
import com.campsite1191.cove.media.youtubeapi.common.models.gen.titleProp
import kotlin.properties.Delegates

internal open class NotificationStateImpl(
    val notificationStateItem: NotificationStateItem,
    val selectedSateId: Int?,
    val channelId: String?,
    val params: String?,
    val isSubscribed: Boolean
) : NotificationState {
    private var selected: Boolean? = null
    var allStates: List<NotificationStateImpl> by Delegates.notNull()

    override val isSelected: Boolean get() {
        return selected ?: (notificationStateItem.stateId == selectedSateId)
    }

    override val title: String? get() {
        return notificationStateItem.titleProp
    }

    val stateParams = notificationStateItem.stateParams

    val index by lazy { allStates.indexOf(this) }

    fun updateSelected() {
        allStates.forEach { it.selected = it == this }
    }
}
