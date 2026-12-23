package com.campsite1191.cove.media.youtubeapi.next.impl

import com.campsite1191.cove.media.mediaserviceinterfaces.data.Collaborator
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getHighResThumbnailUrl
import com.campsite1191.cove.media.youtubeapi.next.gen.EngagementPanel
import com.campsite1191.cove.media.youtubeapi.next.gen.getChannelHandle
import com.campsite1191.cove.media.youtubeapi.next.gen.getCollaboratorName
import com.campsite1191.cove.media.youtubeapi.next.gen.getCollaboratorSubscriberCount
import com.campsite1191.cove.media.youtubeapi.next.gen.getThumbnails
import com.campsite1191.cove.media.youtubeapi.next.gen.isCollaboratorSubscribed

/**
 * A channel of a collaboration, from its panel (the one YouTube opens when the channel is picked among the collaborators)
 */
internal class CollaboratorImpl(panel: EngagementPanel, override val channelId: String) : Collaborator {
    override val title = panel.getCollaboratorName()
    override val handle = panel.getChannelHandle()
    override val avatarUrl = panel.getThumbnails()?.getHighResThumbnailUrl()
    override val subscriberCount = panel.getCollaboratorSubscriberCount()
    private val isSubscribedItem = panel.isCollaboratorSubscribed() ?: false

    /**
     * Signed out: the subscriptions kept on the device tell (see WatchNextService.getMetadata)
     */
    var isSubscribedOverride: Boolean? = null

    override val isSubscribed: Boolean get() = isSubscribedOverride ?: isSubscribedItem

    override fun toString(): String = "$title ($channelId)"
}
