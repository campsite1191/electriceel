package com.campsite1191.cove.media.youtubeapi.next.impl

import com.campsite1191.cove.media.mediaserviceinterfaces.data.Collaborator
import com.campsite1191.cove.media.youtubeapi.common.models.gen.highResThumbnailUrl
import com.campsite1191.cove.media.youtubeapi.next.gen.EngagementPanel
import com.campsite1191.cove.media.youtubeapi.next.gen.channelHandle
import com.campsite1191.cove.media.youtubeapi.next.gen.collaboratorName
import com.campsite1191.cove.media.youtubeapi.next.gen.collaboratorSubscriberCount
import com.campsite1191.cove.media.youtubeapi.next.gen.thumbnailsProp
import com.campsite1191.cove.media.youtubeapi.next.gen.isCollaboratorSubscribed

/**
 * A channel of a collaboration, from its panel (the one YouTube opens when the channel is picked among the collaborators)
 */
internal class CollaboratorImpl(panel: EngagementPanel, override val channelId: String) : Collaborator {
    override val title = panel.collaboratorName
    override val handle = panel.channelHandle
    override val avatarUrl = panel.thumbnailsProp?.highResThumbnailUrl
    override val subscriberCount = panel.collaboratorSubscriberCount
    private val isSubscribedItem = panel.isCollaboratorSubscribed() ?: false

    /**
     * Signed out: the subscriptions kept on the device tell (see WatchNextService.getMetadata)
     */
    var isSubscribedOverride: Boolean? = null

    override val isSubscribed: Boolean get() = isSubscribedOverride ?: isSubscribedItem

    override fun toString(): String = "$title ($channelId)"
}
