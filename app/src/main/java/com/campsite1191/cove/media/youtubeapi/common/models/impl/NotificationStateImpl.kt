package com.campsite1191.cove.media.youtubeapi.common.models.impl

import com.campsite1191.cove.media.mediaserviceinterfaces.data.NotificationState
import com.campsite1191.cove.media.youtubeapi.common.models.gen.NotificationStateItem
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getStateId
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getStateParams
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getTitle

internal open class NotificationStateImpl(
    val notificationStateItem: NotificationStateItem,
    val selectedSateId: Int?,
    val channelId: String?,
    val params: String?,
    val isSubscribed: Boolean
) : NotificationState {
    private var _selected: Boolean? = null
    lateinit var allStates: List<NotificationStateImpl>

    override val isSelected: Boolean get() {
        return _selected ?: (notificationStateItem.getStateId() == selectedSateId)
    }

    override val title: String? get() {
        return notificationStateItem.getTitle()
    }

    val stateParams = notificationStateItem.getStateParams()

    val index by lazy { allStates.indexOf(this) }

    fun setSelected() {
        allStates.forEach { it._selected = it == this }
    }
}
