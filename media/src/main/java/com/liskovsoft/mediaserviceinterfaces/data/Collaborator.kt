package com.liskovsoft.mediaserviceinterfaces.data

/**
 * A channel of a collaboration: one of the channels the byline shows as "X and Y" (see [MediaItemMetadata.getCollaborators])
 */
interface Collaborator : VideoChannel {
    /**
     * The channel's avatar, null when unknown
     */
    fun getAvatarUrl(): String?

    /**
     * E.g. "286K subscribers", null when the channel hides it
     */
    fun getSubscriberCount(): String?

    fun isSubscribed(): Boolean
}
